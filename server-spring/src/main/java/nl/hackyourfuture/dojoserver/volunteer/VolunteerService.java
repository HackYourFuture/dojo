package nl.hackyourfuture.dojoserver.volunteer;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validator;
import lombok.RequiredArgsConstructor;
import nl.hackyourfuture.dojoserver.authentication.AuthenticatedUser;
import nl.hackyourfuture.dojoserver.filestorage.StoredFile;
import nl.hackyourfuture.dojoserver.mentorship.MentorshipService;
import nl.hackyourfuture.dojoserver.partner.organisation.Organisation;
import nl.hackyourfuture.dojoserver.partner.organisation.OrganisationRepository;
import nl.hackyourfuture.dojoserver.picture.PictureService;
import nl.hackyourfuture.dojoserver.search.SearchService;
import nl.hackyourfuture.dojoserver.shared.JsonMergePatch;
import nl.hackyourfuture.dojoserver.shared.RandomUtils;
import nl.hackyourfuture.dojoserver.shared.exception.DojoBadRequestException;
import nl.hackyourfuture.dojoserver.shared.exception.DojoConflictException;
import nl.hackyourfuture.dojoserver.shared.exception.DojoNotFoundException;
import nl.hackyourfuture.dojoserver.slack.FieldChange;
import nl.hackyourfuture.dojoserver.slack.SlackNotificationSender;
import nl.hackyourfuture.dojoserver.volunteer.dto.VolunteerCsv;
import nl.hackyourfuture.dojoserver.volunteer.dto.VolunteerFilter;
import nl.hackyourfuture.dojoserver.volunteer.dto.VolunteerPictureResponse;
import nl.hackyourfuture.dojoserver.volunteer.dto.VolunteerRequest;
import nl.hackyourfuture.dojoserver.volunteer.dto.VolunteerResponse;
import nl.hackyourfuture.dojoserver.volunteer.dto.VolunteerSummaryResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.PredicateSpecification;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;
import org.springframework.web.multipart.MultipartFile;
import tools.jackson.databind.node.ObjectNode;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class VolunteerService {
    private final VolunteerRepository volunteerRepository;
    private final OrganisationRepository organisationRepository;
    private final JsonMergePatch jsonMergePatch;
    private final Validator validator;
    private final SlackNotificationSender slackNotificationSender;
    private final PictureService pictureService;
    private final MentorshipService mentorshipService;

    @Transactional(readOnly = true)
    public Page<VolunteerSummaryResponse> getVolunteers(VolunteerFilter filter, int page, int size) {
        // For all volunteers, not only the page's, because the paired filter runs before paging.
        Map<String, Long> activeMentorshipCounts = mentorshipService.getActiveMentorshipCounts();
        Page<Volunteer> volunteers = volunteerRepository.findAll(
                specification(filter, activeMentorshipCounts.keySet()),
                PageRequest.of(page, size, sort(filter.direction())));
        return volunteers.map(volunteer -> VolunteerSummaryResponse.from(volunteer,
                activeMentorshipCounts.getOrDefault(volunteer.getId(), 0L)));
    }

    // Every volunteer the filters match as CSV, in the list's order.
    @Transactional(readOnly = true)
    public String exportVolunteers(VolunteerFilter filter) {
        Map<String, Long> activeMentorshipCounts = mentorshipService.getActiveMentorshipCounts();
        List<Volunteer> volunteers = volunteerRepository.findAll(
                specification(filter, activeMentorshipCounts.keySet()),
                Pageable.unpaged(sort(filter.direction()))).getContent();
        return VolunteerCsv.of(volunteers, activeMentorshipCounts);
    }

    @Transactional(readOnly = true)
    public VolunteerResponse getVolunteer(String id) {
        return VolunteerResponse.from(findVolunteer(id));
    }

    @Transactional
    public VolunteerResponse createVolunteer(AuthenticatedUser currentUser, VolunteerRequest request) {
        if (volunteerRepository.existsByEmailIgnoreCase(request.email())) {
            throw new DojoConflictException("Email is already in use by another volunteer.");
        }

        var newVolunteer = Volunteer.builder()
                .id(RandomUtils.generateRandomId())
                .firstName(request.firstName())
                .lastName(request.lastName())
                .gender(request.gender())
                .pronouns(request.pronouns())
                .isRemote(request.isRemote())
                .jobRole(request.jobRole())
                .email(request.email())
                .phone(request.phone())
                .githubHandle(request.githubHandle())
                .slackId(request.slackId())
                .linkedinUrl(request.linkedinUrl())
                .status(request.status())
                .volunteerTypes(request.volunteerTypes())
                .expertise(request.expertise())
                .rolePreferences(request.rolePreferences())
                .notes(request.notes())
                .build();
        newVolunteer.setOrganisation(requireOrganisation(request.organisationId()));

        Volunteer created = volunteerRepository.save(newVolunteer);
        slackNotificationSender.volunteerCreated(currentUser.name(), created);
        return VolunteerResponse.from(created);
    }

    // Partial update: the sent fields overlay the stored volunteer, and the merged whole is validated.
    @Transactional
    public VolunteerResponse updateVolunteer(AuthenticatedUser currentUser, String id, ObjectNode patch) {
        Volunteer volunteer = findVolunteer(id);
        VolunteerRequest current = VolunteerRequest.from(volunteer);
        VolunteerRequest merged = jsonMergePatch.apply(current, patch);

        // Manually run validation on the merged data because we use `ObjectNode` in the body.
        Set<ConstraintViolation<VolunteerRequest>> violations = validator.validate(merged);
        if (!violations.isEmpty()) {
            throw new ConstraintViolationException(violations);
        }

        // Changed email - check for duplicates. A plain rename would otherwise conflict with itself.
        String newEmail = merged.email();
        boolean emailChanged = !volunteer.getEmail().equalsIgnoreCase(newEmail);
        if (emailChanged && volunteerRepository.existsByEmailIgnoreCase(newEmail)) {
            throw new DojoConflictException("Email is already in use by another volunteer.");
        }

        volunteer.setFirstName(merged.firstName());
        volunteer.setLastName(merged.lastName());
        volunteer.setGender(merged.gender());
        volunteer.setPronouns(merged.pronouns());
        volunteer.setRemote(merged.isRemote());
        String previousCompanyName = volunteer.getCompanyName();
        // Only when it changes, so a volunteer without a link keeps the company's text.
        if (!Objects.equals(merged.organisationId(), volunteer.getOrganisationId())) {
            volunteer.setOrganisation(requireOrganisation(merged.organisationId()));
        }
        volunteer.setJobRole(merged.jobRole());
        volunteer.setEmail(newEmail);
        volunteer.setPhone(merged.phone());
        volunteer.setGithubHandle(merged.githubHandle());
        volunteer.setSlackId(merged.slackId());
        volunteer.setLinkedinUrl(merged.linkedinUrl());
        volunteer.setStatus(merged.status());
        volunteer.setVolunteerTypes(merged.volunteerTypes());
        volunteer.setExpertise(merged.expertise());
        volunteer.setRolePreferences(merged.rolePreferences());
        volunteer.setNotes(merged.notes());

        // The message names the companies instead of their ids, so a link to the same name is no change.
        List<FieldChange> changes = FieldChange.between(current, merged).stream()
                .map(change -> change.field().equals("organisationId")
                        ? new FieldChange("companyName", previousCompanyName, volunteer.getCompanyName())
                        : change)
                .filter(change -> !Objects.equals(change.from(), change.to()))
                .toList();
        slackNotificationSender.volunteerUpdated(currentUser.name(), volunteer, changes);
        return VolunteerResponse.from(volunteer);
    }

    @Transactional
    public void deleteVolunteer(AuthenticatedUser currentUser, String id) {
        Volunteer volunteer = findVolunteer(id);
        volunteerRepository.delete(volunteer);
        // Flush before touching storage, so a delete the database refuses keeps the pictures.
        volunteerRepository.flush();
        pictureService.deleteAll(volunteer);
        slackNotificationSender.volunteerDeleted(currentUser.name(), volunteer);
    }

    @Transactional(readOnly = true)
    public StoredFile getPicture(String volunteerId, String pictureId) {
        return pictureService.download(findVolunteer(volunteerId), pictureId);
    }

    @Transactional(readOnly = true)
    public StoredFile getThumbnail(String volunteerId, String pictureId) {
        return pictureService.downloadThumbnail(findVolunteer(volunteerId), pictureId);
    }

    @Transactional
    public VolunteerPictureResponse setPicture(String volunteerId, MultipartFile file) {
        Volunteer volunteer = findVolunteer(volunteerId);
        pictureService.save(volunteer, file);
        return VolunteerPictureResponse.from(volunteer);
    }

    @Transactional
    public void deletePicture(String volunteerId, String pictureId) {
        pictureService.delete(findVolunteer(volunteerId), pictureId);
    }

    private Volunteer findVolunteer(String id) {
        return volunteerRepository.findById(id).orElseThrow(() -> new DojoNotFoundException("Volunteer", id));
    }

    // The organisation a request refers to by id, or null without one.
    private Organisation requireOrganisation(String id) {
        if (id == null) {
            return null;
        }
        return organisationRepository.findById(id).orElseThrow(() -> new DojoBadRequestException(
                "The organisation with id '" + id + "' does not exist."));
    }

    // The list's filters, each only when given; a volunteer must match every one of them.
    private Specification<Volunteer> specification(VolunteerFilter filter, Set<String> pairedIds) {
        List<PredicateSpecification<Volunteer>> predicates = new ArrayList<>();
        String query = filter.q();
        if (query != null && !query.isBlank()) {
            // The search's close spellings can't be queried, so the matching ids come from Java.
            List<String> ids = volunteerRepository.findAll().stream()
                    .filter(volunteer -> SearchService.matches(volunteer, query))
                    .map(Volunteer::getId)
                    .toList();
            predicates.add(VolunteerSpecifications.idIn(ids));
        }
        if (!CollectionUtils.isEmpty(filter.status())) {
            predicates.add(VolunteerSpecifications.statusIn(filter.status()));
        }
        if (!CollectionUtils.isEmpty(filter.type())) {
            predicates.add(VolunteerSpecifications.volunteerTypeIn(filter.type()));
        }
        if (!CollectionUtils.isEmpty(filter.expertise())) {
            predicates.add(VolunteerSpecifications.expertiseIn(filter.expertise()));
        }
        if (!CollectionUtils.isEmpty(filter.rolePreference())) {
            predicates.add(VolunteerSpecifications.rolePreferenceIn(filter.rolePreference()));
        }
        if (!CollectionUtils.isEmpty(filter.paired())) {
            predicates.add(VolunteerSpecifications.pairedIn(filter.paired(), pairedIds));
        }
        return Specification.where(PredicateSpecification.allOf(predicates));
    }

    private static Sort sort(Sort.Direction direction) {
        return Sort.by(Sort.Order.by("firstName").with(direction).ignoreCase(),
                Sort.Order.asc("lastName").ignoreCase(), Sort.Order.asc("id"));
    }
}

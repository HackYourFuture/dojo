package nl.hackyourfuture.dojoserver.partner.organisation;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validator;
import lombok.RequiredArgsConstructor;
import nl.hackyourfuture.dojoserver.admin.user.User;
import nl.hackyourfuture.dojoserver.admin.user.UserRepository;
import nl.hackyourfuture.dojoserver.authentication.AuthenticatedUser;
import nl.hackyourfuture.dojoserver.filestorage.StoredFile;
import nl.hackyourfuture.dojoserver.geo.GeoService;
import nl.hackyourfuture.dojoserver.partner.contactperson.ContactPersonService;
import nl.hackyourfuture.dojoserver.partner.contactperson.dto.ContactPersonResponse;
import nl.hackyourfuture.dojoserver.partner.organisation.dto.OrganisationContactCsv;
import nl.hackyourfuture.dojoserver.partner.organisation.dto.OrganisationCsv;
import nl.hackyourfuture.dojoserver.partner.organisation.dto.OrganisationFilter;
import nl.hackyourfuture.dojoserver.partner.organisation.dto.OrganisationPictureResponse;
import nl.hackyourfuture.dojoserver.partner.organisation.dto.OrganisationRequest;
import nl.hackyourfuture.dojoserver.partner.organisation.dto.OrganisationResponse;
import nl.hackyourfuture.dojoserver.partner.organisation.dto.OrganisationSummaryResponse;
import nl.hackyourfuture.dojoserver.partner.organisation.dto.OrganisationTraineeResponse;
import nl.hackyourfuture.dojoserver.partner.organisation.dto.OrganisationVolunteerResponse;
import nl.hackyourfuture.dojoserver.picture.PictureService;
import nl.hackyourfuture.dojoserver.search.SearchService;
import nl.hackyourfuture.dojoserver.shared.JsonMergePatch;
import nl.hackyourfuture.dojoserver.shared.RandomUtils;
import nl.hackyourfuture.dojoserver.shared.exception.DojoBadRequestException;
import nl.hackyourfuture.dojoserver.shared.exception.DojoConflictException;
import nl.hackyourfuture.dojoserver.shared.exception.DojoNotFoundException;
import nl.hackyourfuture.dojoserver.slack.SlackNotificationSender;
import nl.hackyourfuture.dojoserver.trainee.employmenthistory.EmploymentHistory;
import nl.hackyourfuture.dojoserver.trainee.employmenthistory.EmploymentHistoryRepository;
import nl.hackyourfuture.dojoserver.trainee.profile.TraineeRepository;
import nl.hackyourfuture.dojoserver.volunteer.VolunteerRepository;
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

import java.text.Collator;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class OrganisationService {
    private final OrganisationRepository organisationRepository;
    private final UserRepository userRepository;
    private final VolunteerRepository volunteerRepository;
    private final EmploymentHistoryRepository employmentHistoryRepository;
    private final TraineeRepository traineeRepository;
    private final ContactPersonService contactPersonService;
    private final JsonMergePatch jsonMergePatch;
    private final Validator validator;
    private final PictureService pictureService;
    private final SlackNotificationSender slackNotificationSender;
    private final GeoService geoService;

    @Transactional(readOnly = true)
    public Page<OrganisationSummaryResponse> getOrganisations(OrganisationFilter filter, int page, int size) {
        PageRequest pageRequest = PageRequest.of(page, size, sort(filter.direction()));
        Page<Organisation> organisations = organisationRepository.findAll(specification(filter), pageRequest);
        Map<String, User> users = usersMap();
        return organisations.map(organisation -> OrganisationSummaryResponse.from(organisation, users));
    }

    // Every organisation the filters match as CSV, in the list's order. Built here, where the lazy city can be read.
    @Transactional(readOnly = true)
    public String exportOrganisations(OrganisationFilter filter) {
        return OrganisationCsv.of(findMatching(filter), usersMap());
    }

    // Every contact person of the organisations the filters match as CSV, one row each, in the list's order.
    @Transactional(readOnly = true)
    public String exportContactPersons(OrganisationFilter filter) {
        List<Organisation> organisations = findMatching(filter);
        Map<String, List<ContactPersonResponse>> contactPersons = contactPersonService.getContactPersonsByOrganisation(
                organisations.stream().map(Organisation::getId).toList());
        return OrganisationContactCsv.of(organisations, contactPersons);
    }

    @Transactional(readOnly = true)
    public OrganisationResponse getOrganisation(String id) {
        var organisation = findOrganisation(id);
        return toResponse(organisation);
    }

    @Transactional
    public OrganisationResponse createOrganisation(AuthenticatedUser currentUser, OrganisationRequest request) {
        checkResponsibles(request.responsibleIds());
        var newOrganisation = Organisation.builder()
                .id(RandomUtils.generateRandomId())
                .name(request.name())
                .websiteUrl(request.websiteUrl())
                .linkedinUrl(request.linkedinUrl())
                .city(geoService.getCity(request.cityId()))
                .status(request.status())
                .notes(request.notes())
                .partnershipTypes(request.partnershipTypes())
                .responsibleIds(request.responsibleIds())
                .build();

        Organisation created = organisationRepository.save(newOrganisation);
        slackNotificationSender.organisationCreated(currentUser.name(), created);
        return toResponse(created);
    }

    // Partial update: the sent fields overlay the stored organisation, and the merged whole is validated.
    @Transactional
    public OrganisationResponse updateOrganisation(String id, ObjectNode patch) {
        Organisation organisation = findOrganisation(id);
        OrganisationRequest merged = jsonMergePatch.apply(OrganisationRequest.from(organisation), patch);

        // Manually run validation on the merged data because we use `ObjectNode` in the body.
        Set<ConstraintViolation<OrganisationRequest>> violations = validator.validate(merged);
        if (!violations.isEmpty()) {
            throw new ConstraintViolationException(violations);
        }

        // Verify that the responsible are existing UserIDs in the system
        if (!merged.responsibleIds().equals(organisation.getResponsibleIds())) {
            checkResponsibles(merged.responsibleIds());
        }

        organisation.setName(merged.name());
        organisation.setWebsiteUrl(merged.websiteUrl());
        organisation.setLinkedinUrl(merged.linkedinUrl());
        organisation.setCity(geoService.getCity(merged.cityId()));
        organisation.setStatus(merged.status());
        organisation.setNotes(merged.notes());
        organisation.setPartnershipTypes(merged.partnershipTypes());
        organisation.setResponsibleIds(merged.responsibleIds());

        return toResponse(organisation);
    }

    @Transactional
    public void deleteOrganisation(AuthenticatedUser currentUser, String id) {
        Organisation organisation = findOrganisation(id);
        if (volunteerRepository.existsByOrganisation(organisation)
                || employmentHistoryRepository.existsByOrganisation(organisation)) {
            throw new DojoConflictException("The organisation is still the company of a volunteer or a trainee.");
        }

        organisationRepository.delete(organisation);
        // Flush before touching storage, so a delete the database refuses keeps the logo.
        organisationRepository.flush();
        pictureService.deleteAll(organisation);
        slackNotificationSender.organisationDeleted(currentUser.name(), organisation);
    }

    @Transactional(readOnly = true)
    public StoredFile getPicture(String organisationId, String pictureId) {
        return pictureService.download(findOrganisation(organisationId), pictureId);
    }

    @Transactional(readOnly = true)
    public StoredFile getThumbnail(String organisationId, String pictureId) {
        return pictureService.downloadThumbnail(findOrganisation(organisationId), pictureId);
    }

    @Transactional
    public OrganisationPictureResponse setPicture(String organisationId, MultipartFile file) {
        Organisation organisation = findOrganisation(organisationId);
        pictureService.save(organisation, file);
        return OrganisationPictureResponse.from(organisation);
    }

    @Transactional
    public void deletePicture(String organisationId, String pictureId) {
        pictureService.delete(findOrganisation(organisationId), pictureId);
    }

    private Organisation findOrganisation(String id) {
        return organisationRepository.findById(id).orElseThrow(() -> new DojoNotFoundException("Organisation", id));
    }

    private OrganisationResponse toResponse(Organisation organisation) {
        return OrganisationResponse.from(organisation, usersMap(), findTrainees(organisation),
                findVolunteers(organisation));
    }

    // Each trainee once, the latest start year first.
    private List<OrganisationTraineeResponse> findTrainees(Organisation organisation) {
        Map<String, List<EmploymentHistory>> employment = employmentHistoryRepository
                .findByOrganisationOrderByStartDateAscCreatedAtAsc(organisation)
                .stream()
                .collect(Collectors.groupingBy(EmploymentHistory::getTraineeId));
        return traineeRepository.findAllById(employment.keySet())
                .stream()
                .map(trainee -> OrganisationTraineeResponse.from(trainee, employment.get(trainee.getId())))
                .sorted(Comparator.comparingInt(OrganisationTraineeResponse::startYear)
                        .reversed()
                        .thenComparing(OrganisationTraineeResponse::name, Collator.getInstance(Locale.ROOT)))
                .toList();
    }

    private List<OrganisationVolunteerResponse> findVolunteers(Organisation organisation) {
        Sort byName = Sort.by(Sort.Order.by("firstName").ignoreCase(), Sort.Order.by("lastName").ignoreCase(),
                Sort.Order.by("id"));
        return volunteerRepository.findByOrganisation(organisation, byName)
                .stream()
                .map(OrganisationVolunteerResponse::from)
                .toList();
    }

    private Map<String, User> usersMap() {
        return userRepository
                .findAll()
                .stream()
                .collect(Collectors.toMap(User::getId, Function.identity()));
    }

    // The ids have no foreign key, so each one is checked to be a user.
    private void checkResponsibles(List<String> ids) {
        for (String id : ids) {
            if (!userRepository.existsById(id)) {
                throw new DojoBadRequestException("The responsible with id '" + id + "' is not a user.");
            }
        }
    }

    // Every organisation the filters match, in the list's order.
    private List<Organisation> findMatching(OrganisationFilter filter) {
        return organisationRepository.findAll(specification(filter), Pageable.unpaged(sort(filter.direction())))
                .getContent();
    }

    // The list's filters, each only when given; an organisation must match every one of them.
    private Specification<Organisation> specification(OrganisationFilter filter) {
        List<PredicateSpecification<Organisation>> predicates = new ArrayList<>();
        String query = filter.q();
        if (query != null && !query.isBlank()) {
            // The search's close spellings can't be queried, so the matching ids come from Java.
            List<String> ids = organisationRepository.findAll().stream()
                    .filter(organisation -> SearchService.matches(organisation, query))
                    .map(Organisation::getId)
                    .toList();
            predicates.add(OrganisationSpecifications.idIn(ids));
        }
        if (!CollectionUtils.isEmpty(filter.status())) {
            predicates.add(OrganisationSpecifications.statusIn(filter.status()));
        }
        if (!CollectionUtils.isEmpty(filter.responsibleId())) {
            predicates.add(OrganisationSpecifications.responsibleIdIn(filter.responsibleId()));
        }
        if (!CollectionUtils.isEmpty(filter.partnership())) {
            predicates.add(OrganisationSpecifications.partnershipTypeIn(filter.partnership()));
        }
        if (!CollectionUtils.isEmpty(filter.province())) {
            predicates.add(OrganisationSpecifications.provinceIn(filter.province()));
        }
        return Specification.where(PredicateSpecification.allOf(predicates));
    }

    private static Sort sort(Sort.Direction direction) {
        return Sort.by(Sort.Order.by("name").with(direction).ignoreCase()).and(Sort.by("id"));
    }
}

package nl.hackyourfuture.dojoserver.trainee.employmenthistory;

import lombok.RequiredArgsConstructor;
import nl.hackyourfuture.dojoserver.authentication.AuthenticatedUser;
import nl.hackyourfuture.dojoserver.partner.organisation.Organisation;
import nl.hackyourfuture.dojoserver.partner.organisation.OrganisationRepository;
import nl.hackyourfuture.dojoserver.shared.RandomUtils;
import nl.hackyourfuture.dojoserver.shared.exception.DojoBadRequestException;
import nl.hackyourfuture.dojoserver.shared.exception.DojoNotFoundException;
import nl.hackyourfuture.dojoserver.slack.SlackNotificationSender;
import nl.hackyourfuture.dojoserver.trainee.employmenthistory.dto.EmploymentHistoryRequest;
import nl.hackyourfuture.dojoserver.trainee.employmenthistory.dto.EmploymentHistoryResponse;
import nl.hackyourfuture.dojoserver.trainee.profile.Trainee;
import nl.hackyourfuture.dojoserver.trainee.profile.TraineeRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class EmploymentHistoryService {
    private final EmploymentHistoryRepository employmentHistoryRepository;
    private final TraineeRepository traineeRepository;
    private final OrganisationRepository organisationRepository;
    private final SlackNotificationSender slackNotificationSender;

    @Transactional(readOnly = true)
    public List<EmploymentHistoryResponse> getEmploymentHistory(String traineeId) {
        requireTrainee(traineeId);
        return employmentHistoryRepository.findByTraineeIdOrderByStartDateDescCreatedAtDesc(traineeId).stream()
                .map(EmploymentHistoryResponse::from)
                .toList();
    }

    /** The employment history per trainee, most recent first, for the ids given. A trainee without one is absent. */
    @Transactional(readOnly = true)
    public Map<String, List<EmploymentHistoryResponse>> getEmploymentHistories(Collection<String> traineeIds) {
        return employmentHistoryRepository.findByTraineeIdInOrderByStartDateDescCreatedAtDesc(traineeIds).stream()
                .collect(Collectors.groupingBy(EmploymentHistory::getTraineeId,
                        Collectors.mapping(EmploymentHistoryResponse::from, Collectors.toList())));
    }

    @Transactional
    public EmploymentHistoryResponse createEmploymentHistory(AuthenticatedUser currentUser, String traineeId,
            EmploymentHistoryRequest request) {
        Trainee trainee = requireTrainee(traineeId);
        validateDates(request);

        var newRecord = EmploymentHistory.builder()
                .id(RandomUtils.generateRandomId())
                .traineeId(traineeId)
                .type(request.type())
                .role(request.role())
                .startDate(request.startDate())
                .endDate(request.endDate())
                .feeCollected(request.feeCollected())
                .feeAmount(request.feeAmount())
                .comments(request.comments())
                .build();
        newRecord.setOrganisation(requireOrganisation(request.organisationId()));

        EmploymentHistory created = employmentHistoryRepository.save(newRecord);
        slackNotificationSender.traineeEmploymentHistoryCreated(currentUser.name(), trainee, created);
        return EmploymentHistoryResponse.from(created);
    }

    @Transactional
    public EmploymentHistoryResponse updateEmploymentHistory(String traineeId, String id,
            EmploymentHistoryRequest request) {
        EmploymentHistory employmentHistory = findEmploymentHistory(traineeId, id);
        validateDates(request);

        employmentHistory.setType(request.type());
        employmentHistory.setOrganisation(requireOrganisation(request.organisationId()));
        employmentHistory.setRole(request.role());
        employmentHistory.setStartDate(request.startDate());
        employmentHistory.setEndDate(request.endDate());
        employmentHistory.setFeeCollected(request.feeCollected());
        employmentHistory.setFeeAmount(request.feeAmount());
        employmentHistory.setComments(request.comments());

        return EmploymentHistoryResponse.from(employmentHistory);
    }

    @Transactional
    public void deleteEmploymentHistory(String traineeId, String id) {
        employmentHistoryRepository.delete(findEmploymentHistory(traineeId, id));
    }

    /** Every endpoint here is nested under a trainee, so an unknown trainee id is a 404 of its own. */
    private Trainee requireTrainee(String traineeId) {
        return traineeRepository.findById(traineeId)
                .orElseThrow(() -> new DojoNotFoundException("Trainee", traineeId));
    }

    private Organisation requireOrganisation(String organisationId) {
        return organisationRepository.findById(organisationId).orElseThrow(() -> new DojoBadRequestException(
                "The organisation with id '" + organisationId + "' does not exist."));
    }

    private EmploymentHistory findEmploymentHistory(String traineeId, String id) {
        requireTrainee(traineeId);
        return employmentHistoryRepository.findByIdAndTraineeId(id, traineeId)
                .orElseThrow(() -> new DojoNotFoundException("Employment history", id));
    }

    /** Bean validation cannot compare two fields, so the date order is checked here. */
    private void validateDates(EmploymentHistoryRequest request) {
        if (request.endDate() != null && request.endDate().isBefore(request.startDate())) {
            throw new DojoBadRequestException("The end date cannot be before the start date.");
        }
    }
}

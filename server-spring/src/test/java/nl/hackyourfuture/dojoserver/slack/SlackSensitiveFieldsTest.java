package nl.hackyourfuture.dojoserver.slack;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;

import nl.hackyourfuture.dojoserver.config.DojoProperties;
import nl.hackyourfuture.dojoserver.trainee.profile.LearningStatus;
import nl.hackyourfuture.dojoserver.trainee.profile.Trainee;
import nl.hackyourfuture.dojoserver.trainee.profile.dto.TraineeRequest;
import nl.hackyourfuture.dojoserver.volunteer.Volunteer;
import nl.hackyourfuture.dojoserver.volunteer.VolunteerStatus;
import nl.hackyourfuture.dojoserver.volunteer.dto.VolunteerRequest;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.lang.reflect.RecordComponent;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

/** The configured sensitive fields stay out of the update messages. Slack is mocked, so nothing is posted. */
@SpringBootTest
class SlackSensitiveFieldsTest {
    @Autowired
    private SlackNotificationSender sender;
    @Autowired
    private SlackProperties slackProperties;
    @Autowired
    private DojoProperties dojoProperties;
    @MockitoBean
    private SlackClient slackClient;

    @Test
    void traineeUpdateHidesSensitiveFields() {
        sender.traineeUpdated("Reporter", trainee(), List.of(
                new FieldChange("healthCondition", "old secret", "new secret"),
                new FieldChange("learningStatus", LearningStatus.STUDYING, LearningStatus.GRADUATED),
                new FieldChange("emergencyContactName", null, "secret contact")));

        assertThat(postedMessage())
                .contains("| Learning status | Studying | Graduated |\n| Other fields | (in Dojo) | (in Dojo) |\n---")
                .doesNotContain("secret")
                .doesNotContain("Health", "Emergency");
    }

    @Test
    void volunteerUpdateHidesSensitiveFields() {
        var volunteer = Volunteer.builder().id("VOLUNTEER1").firstName("Jane").lastName("Roe").build();

        sender.volunteerUpdated("Reporter", volunteer, List.of(
                new FieldChange("status", VolunteerStatus.ACTIVE, VolunteerStatus.PAUSED),
                new FieldChange("notes", "old secret", "new secret")));

        assertThat(postedMessage())
                .contains("| Status | Active | Paused |")
                .contains("| Other fields | (in Dojo) | (in Dojo) |")
                .doesNotContain("secret", "Notes");
    }

    @Test
    void theListIsConfigurable() {
        var properties = new SlackProperties("", "", Set.of("learningStatus"));

        new SlackNotificationSender(slackClient, dojoProperties, properties).traineeUpdated("Reporter", trainee(),
                List.of(new FieldChange("learningStatus", LearningStatus.STUDYING, LearningStatus.GRADUATED),
                        new FieldChange("startCohort", 50, 51)));

        assertThat(postedMessage()).contains("| Start cohort | 50 | 51 |").doesNotContain("Learning status");
    }

    // A misspelled name would post the field it was meant to hide.
    @Test
    void everyConfiguredFieldExists() {
        List<String> profileFields = Stream.of(TraineeRequest.class, VolunteerRequest.class)
                .flatMap(request -> Stream.of(request.getRecordComponents()))
                .map(RecordComponent::getName)
                .toList();

        assertThat(profileFields).containsAll(slackProperties.sensitiveFields());
    }

    private static Trainee trainee() {
        return Trainee.builder().id("TRAINEE1").firstName("John").lastName("Doe").build();
    }

    private String postedMessage() {
        ArgumentCaptor<String> message = ArgumentCaptor.forClass(String.class);
        verify(slackClient).sendNotification(message.capture());
        return message.getValue();
    }
}

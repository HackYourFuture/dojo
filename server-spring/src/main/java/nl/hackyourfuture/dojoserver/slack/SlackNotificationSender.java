package nl.hackyourfuture.dojoserver.slack;

import lombok.RequiredArgsConstructor;
import nl.hackyourfuture.dojoserver.config.DojoProperties;
import nl.hackyourfuture.dojoserver.interaction.Interaction;
import nl.hackyourfuture.dojoserver.mentorship.Mentorship;
import nl.hackyourfuture.dojoserver.mentorship.checkin.MentorshipCheckin;
import nl.hackyourfuture.dojoserver.partner.organisation.Organisation;
import nl.hackyourfuture.dojoserver.shared.StringUtils;
import nl.hackyourfuture.dojoserver.trainee.assessment.Assessment;
import nl.hackyourfuture.dojoserver.trainee.employmenthistory.EmploymentHistory;
import nl.hackyourfuture.dojoserver.trainee.profile.Trainee;
import nl.hackyourfuture.dojoserver.volunteer.Volunteer;
import org.springframework.stereotype.Service;
import org.springframework.web.util.UriComponentsBuilder;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class SlackNotificationSender {
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d MMM uuuu", Locale.ENGLISH);

    private final SlackClient slackClient;
    private final DojoProperties dojoProperties;
    private final SlackProperties slackProperties;

    public void traineeCreated(String reporter, Trainee trainee) {
        var message = """
                ### :mortar_board: New trainee
                Trainee: %s
                By: %s

                | Status | Cohort |
                | --- | --- |
                | %s | %s |
                ---""".formatted(
                traineeLink(trainee),
                reporter,
                value(trainee.getLearningStatus()),
                value(trainee.getCurrentCohort()));
        slackClient.sendNotification(message);
    }

    public void traineeUpdated(String reporter, Trainee trainee, List<FieldChange> changes) {
        if (changes.isEmpty()) {
            return;
        }

        var message = """
                ### :pencil2: Trainee updated
                Trainee: %s
                By: %s

                | Field | From | To |
                | --- | --- | --- |
                %s---""".formatted(traineeLink(trainee), reporter, changeRows(changes));
        slackClient.sendNotification(message);
    }

    public void traineeDeleted(String reporter, Trainee trainee) {
        // No link: the profile it would point at is gone.
        var message = """
                ### :wastebasket: Trainee deleted
                Trainee: %s
                By: %s
                ---""".formatted(trainee.getDisplayName(), reporter);
        slackClient.sendNotification(message);
    }

    public void traineeInteractionCreated(String reporter, Trainee trainee, Interaction interaction) {
        var message = """
                ### :speech_balloon: Trainee interaction logged
                Trainee: %s
                By: %s

                | Type | Title |
                | --- | --- |
                | %s | %s |
                ---""".formatted(traineeLink(trainee, "interactions"), reporter,
                value(interaction.getType()), cell(interaction.getTitle()));
        slackClient.sendNotification(message);
    }

    public void traineeEmploymentHistoryCreated(String reporter, Trainee trainee, EmploymentHistory employment) {
        var message = """
                ### :briefcase: Employment added
                Trainee: %s
                By: %s

                | Company | Role |
                | --- | --- |
                | %s | %s |
                ---""".formatted(traineeLink(trainee, "employment"), reporter,
                cell(employment.getOrganisation().getName()), cell(employment.getRole()));
        slackClient.sendNotification(message);
    }

    public void traineeAssessmentCreated(String reporter, Trainee trainee, Assessment assessment) {
        var message = """
                ### :clipboard: Assessment added
                Trainee: %s
                By: %s

                | Assessment | Result | Score |
                | --- | --- | --- |
                | %s | %s | %s |
                ---""".formatted(
                traineeLink(trainee, "education"),
                reporter,
                value(assessment.getType()),
                value(assessment.getResult()),
                value(assessment.getScore()));
        slackClient.sendNotification(message);
    }

    public void volunteerCreated(String reporter, Volunteer volunteer) {
        var message = """
                ### :raised_hands: New volunteer
                Volunteer: %s
                By: %s

                | Status | Company |
                | --- | --- |
                | %s | %s |
                ---""".formatted(
                volunteerLink(volunteer),
                reporter,
                value(volunteer.getStatus()),
                cell(volunteer.getOrganisationName()));
        slackClient.sendNotification(message);
    }

    public void volunteerUpdated(String reporter, Volunteer volunteer, List<FieldChange> changes) {
        if (changes.isEmpty()) {
            return;
        }

        var message = """
                ### :pencil2: Volunteer updated
                Volunteer: %s
                By: %s

                | Field | From | To |
                | --- | --- | --- |
                %s---""".formatted(volunteerLink(volunteer), reporter, changeRows(changes));
        slackClient.sendNotification(message);
    }

    public void volunteerDeleted(String reporter, Volunteer volunteer) {
        // No link: the profile it would point at is gone.
        var message = """
                ### :wastebasket: Volunteer deleted
                Volunteer: %s
                By: %s
                ---""".formatted(volunteer.getDisplayName(), reporter);
        slackClient.sendNotification(message);
    }

    public void volunteerInteractionCreated(String reporter, Volunteer volunteer, Interaction interaction) {
        var message = """
                ### :speech_balloon: Volunteer interaction logged
                Volunteer: %s
                By: %s

                | Type | Title |
                | --- | --- |
                | %s | %s |
                ---""".formatted(volunteerLink(volunteer, "interactions"), reporter,
                value(interaction.getType()), cell(interaction.getTitle()));
        slackClient.sendNotification(message);
    }

    public void mentorshipCreated(String reporter, Mentorship mentorship) {
        var message = """
                ### :handshake: New mentorship
                Mentorship: %s
                %s → %s
                By: %s

                | Start date | End date |
                | --- | --- |
                | %s | %s |
                ---""".formatted(
                mentorshipLink(mentorship),
                volunteerLink(mentorship.getVolunteer()),
                traineeLink(mentorship.getTrainee()),
                reporter,
                value(mentorship.getStartDate()),
                value(mentorship.getEndDate()));
        slackClient.sendNotification(message);
    }

    // The notes stay in Dojo: the message only says who checked in and when.
    public void mentorshipCheckinCreated(String reporter, Mentorship mentorship, MentorshipCheckin checkin) {
        var message = """
                ### :calendar: Mentorship check-in logged
                Mentorship: %s
                %s → %s
                By: %s

                | Date | With | Next check-in |
                | --- | --- | --- |
                | %s | %s | %s |
                ---""".formatted(
                mentorshipLink(mentorship),
                volunteerLink(mentorship.getVolunteer()),
                traineeLink(mentorship.getTrainee()),
                reporter,
                value(checkin.getDate()),
                value(checkin.getParticipant()),
                value(mentorship.getNextCheckinDate()));
        slackClient.sendNotification(message);
    }

    public void organisationCreated(String reporter, Organisation organisation) {
        var message = """
                ### :office: New organisation
                Organisation: %s
                By: %s

                | Status | Location |
                | --- | --- |
                | %s | %s |
                ---""".formatted(
                organisationLink(organisation),
                reporter,
                value(organisation.getStatus()),
                cell(organisation.getCity() == null ? null : organisation.getCity().getName()));
        slackClient.sendNotification(message);
    }

    public void organisationDeleted(String reporter, Organisation organisation) {
        // No link: the profile it would point at is gone.
        var message = """
                ### :wastebasket: Organisation deleted
                Organisation: %s
                By: %s
                ---""".formatted(organisation.getName(), reporter);
        slackClient.sendNotification(message);
    }

    public void organisationInteractionCreated(String reporter, Organisation organisation, Interaction interaction) {
        var message = """
                ### :speech_balloon: Organisation interaction logged
                Organisation: %s
                By: %s

                | Type | Title |
                | --- | --- |
                | %s | %s |
                ---""".formatted(organisationLink(organisation, "interactions"), reporter,
                value(interaction.getType()), cell(interaction.getTitle()));
        slackClient.sendNotification(message);
    }

    private String traineeLink(Trainee trainee) {
        return link(trainee.getDisplayName(), trainee.getProfilePath());
    }

    // Links straight to one tab of the profile, as in /trainee/john-doe_c9JoIbbD/interactions.
    private String traineeLink(Trainee trainee, String tab) {
        return link(trainee.getDisplayName(), trainee.getProfilePath() + "/" + tab);
    }

    private String volunteerLink(Volunteer volunteer) {
        return link(volunteer.getDisplayName(), volunteer.getProfilePath());
    }

    private String volunteerLink(Volunteer volunteer, String tab) {
        return link(volunteer.getDisplayName(), volunteer.getProfilePath() + "/" + tab);
    }

    // A mentorship has no name, so its type is the link text.
    private String mentorshipLink(Mentorship mentorship) {
        return link(value(mentorship.getType()), mentorship.getProfilePath());
    }

    private String organisationLink(Organisation organisation) {
        return link(organisation.getName(), organisation.getProfilePath());
    }

    private String organisationLink(Organisation organisation, String tab) {
        return link(organisation.getName(), organisation.getProfilePath() + "/" + tab);
    }

    private String link(String name, String path) {
        var absoluteUrl = UriComponentsBuilder.fromUriString(dojoProperties.baseUrl())
                .path(path)
                .build()
                .toUriString();
        return String.format("[%s](%s)", cell(name), absoluteUrl);
    }

    // One table row per changed field. The sensitive ones share a row without their names or values.
    private String changeRows(List<FieldChange> changes) {
        var rows = new StringBuilder();
        boolean hasSensitiveChange = false;
        for (FieldChange change : changes) {
            if (slackProperties.sensitiveFields().contains(change.field())) {
                hasSensitiveChange = true;
            } else {
                rows.append("| %s | %s | %s |\n".formatted(
                        StringUtils.humanize(change.field()),
                        value(change.from()),
                        value(change.to())));
            }
        }
        if (hasSensitiveChange) {
            rows.append("| Other fields | (in Dojo) | (in Dojo) |\n");
        }
        return rows.toString();
    }

    private static String value(Object object) {
        return switch (object) {
            case null -> "—";
            case Enum<?> constant -> StringUtils.humanize(constant);
            case Boolean flag -> flag ? "Yes" : "No";
            case LocalDate date -> DATE.format(date);
            case Organisation organisation -> cell(organisation.getName());
            case Collection<?> items -> items.isEmpty() ? "—"
                    : items.stream().map(SlackNotificationSender::value).sorted().collect(Collectors.joining(", "));
            default -> cell(String.valueOf(object));
        };
    }

    private static String cell(String value) {
        if (value == null || value.isBlank()) {
            return "—";
        }
        return value
                .replace("|", "\\|")
                .replaceAll("\\s+", " ")
                .strip();
    }
}

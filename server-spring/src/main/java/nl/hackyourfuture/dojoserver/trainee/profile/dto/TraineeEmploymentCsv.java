package nl.hackyourfuture.dojoserver.trainee.profile.dto;

import nl.hackyourfuture.dojoserver.shared.Csv;
import nl.hackyourfuture.dojoserver.trainee.employmenthistory.dto.EmploymentHistoryResponse;
import nl.hackyourfuture.dojoserver.trainee.profile.Trainee;

import java.util.List;
import java.util.Map;
import java.util.function.Function;

/** The employment history export: one row per internship or job, with the trainee's details in front. */
public final class TraineeEmploymentCsv {
    private TraineeEmploymentCsv() {
    }

    // A job with its trainee: one row of the file.
    private record Row(Trainee trainee, EmploymentHistoryResponse job) {
    }

    public static String of(List<Trainee> trainees, Map<String, List<EmploymentHistoryResponse>> jobs) {
        List<Csv.Column<Row>> columns = List.of(
                trainee("Trainee ID", Trainee::getId),
                trainee("First name", Trainee::getFirstName),
                trainee("Last name", Trainee::getLastName),
                trainee("Preferred name", Trainee::getPreferredName),
                trainee("Gender", Trainee::getGender),
                trainee("Pronouns", Trainee::getPronouns),
                trainee("City", trainee -> trainee.getCity() == null ? null : trainee.getCity().getName()),
                trainee("English level", Trainee::getEnglishLevel),
                trainee("Professional Dutch", Trainee::getProfessionalDutch),
                trainee("Country of origin", Trainee::getCountryOfOrigin),
                trainee("Background", Trainee::getBackground),
                trainee("NL arrival date", Trainee::getNlArrivalDate),
                trainee("First permit issue date", Trainee::getFirstPermitIssueDate),
                trainee("Financial support", Trainee::getFinancialSupport),
                trainee("Education level", Trainee::getEducationLevel),
                trainee("Education background", Trainee::getEducationBackground),
                trainee("Comments", Trainee::getComments),
                trainee("ESF ID", Trainee::getEsfId),
                trainee("Email", Trainee::getEmail),
                trainee("Slack ID", Trainee::getSlackId),
                trainee("Phone", Trainee::getPhone),
                trainee("GitHub handle", Trainee::getGithubHandle),
                trainee("LinkedIn URL", Trainee::getLinkedinUrl),
                trainee("Start cohort", Trainee::getStartCohort),
                trainee("Current cohort", Trainee::getCurrentCohort),
                trainee("Track", Trainee::getTrack),
                trainee("Learning status", Trainee::getLearningStatus),
                trainee("Start date", Trainee::getStartDate),
                trainee("Graduation date", Trainee::getGraduationDate),
                trainee("Quit date", Trainee::getQuitDate),
                trainee("Quit reason", Trainee::getQuitReason),
                trainee("Job path", Trainee::getJobPath),
                trainee("Job support end date", Trainee::getJobSupportEndDate),
                trainee("Has car", Trainee::getHasCar),
                job("Employment type", EmploymentHistoryResponse::type),
                job("Company", job -> job.organisation() == null ? null : job.organisation().name()),
                job("Role", EmploymentHistoryResponse::role),
                job("Employment start date", EmploymentHistoryResponse::startDate),
                job("Employment end date", EmploymentHistoryResponse::endDate),
                job("Fee collected", EmploymentHistoryResponse::feeCollected),
                job("Fee amount", EmploymentHistoryResponse::feeAmount),
                job("Employment comments", EmploymentHistoryResponse::comments));

        List<Row> rows = trainees.stream()
                .flatMap(trainee -> jobs.getOrDefault(trainee.getId(), List.of()).stream()
                        .map(job -> new Row(trainee, job)))
                .toList();
        return Csv.of(columns, rows);
    }

    private static Csv.Column<Row> trainee(String header, Function<Trainee, Object> field) {
        return new Csv.Column<>(header, row -> field.apply(row.trainee()));
    }

    private static Csv.Column<Row> job(String header, Function<EmploymentHistoryResponse, Object> field) {
        return new Csv.Column<>(header, row -> field.apply(row.job()));
    }
}

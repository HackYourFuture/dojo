package nl.hackyourfuture.dojoserver.trainee.profile.dto;

import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import nl.hackyourfuture.dojoserver.trainee.profile.JobPath;
import nl.hackyourfuture.dojoserver.trainee.profile.LearningStatus;
import org.springframework.data.domain.Sort;

import java.util.List;

/** The trainee list's filters and order, read from the query string by the list and its exports. */
public record TraineeFilter(
        @Parameter(description = "Only trainees the search finds for these words: by name, email, GitHub handle"
                + " or comments, close spellings included", example = "mariam h")
        @Size(max = 100)
        String q,

        @Parameter(description = "Only trainees with one of these learning statuses")
        List<LearningStatus> status,

        @Parameter(description = "Only trainees on one of these job paths")
        List<JobPath> jobPath,

        @Parameter(description = "Only trainees whose city is in one of these provinces, by their English name",
                example = "North Holland")
        List<String> province,

        @Parameter(description = "Only trainees whose current cohort is this one or later", example = "0")
        Integer startCohort,

        @Parameter(description = "Only trainees whose current cohort is this one or earlier", example = "99")
        Integer endCohort,

        @Parameter(description = "The direction to order the cohorts in")
        @Schema(defaultValue = "ASC")
        Sort.Direction direction
) {
    public TraineeFilter {
        direction = direction == null ? Sort.Direction.ASC : direction;
    }
}

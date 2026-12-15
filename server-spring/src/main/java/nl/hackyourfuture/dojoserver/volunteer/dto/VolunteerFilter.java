package nl.hackyourfuture.dojoserver.volunteer.dto;

import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import nl.hackyourfuture.dojoserver.volunteer.VolunteerAssignmentType;
import nl.hackyourfuture.dojoserver.volunteer.VolunteerExpertise;
import nl.hackyourfuture.dojoserver.volunteer.VolunteerStatus;
import nl.hackyourfuture.dojoserver.volunteer.VolunteerType;
import org.springframework.data.domain.Sort;

import java.util.List;

/** The volunteer list's filters and order, read from the query string by the list and its export. */
public record VolunteerFilter(
        @Parameter(description = "Only volunteers the search finds for these words: by name, email, GitHub"
                + " handle, company, job role or notes, close spellings included", example = "jan")
        @Size(max = 100)
        String q,

        @Parameter(description = "Only volunteers with one of these statuses")
        List<VolunteerStatus> status,

        @Parameter(description = "Only volunteers of at least one of these types")
        List<VolunteerType> type,

        @Parameter(description = "Only volunteers with at least one of these kinds of expertise")
        List<VolunteerExpertise> expertise,

        @Parameter(description = "Only volunteers who prefer at least one of these roles")
        List<VolunteerAssignmentType> rolePreference,

        @Parameter(description = "Only volunteers who are paired with a trainee in an active mentorship (true),"
                + " or who are not (false)")
        List<Boolean> paired,

        @Parameter(description = "The direction to order the first names in")
        @Schema(defaultValue = "ASC")
        Sort.Direction direction
) {
    public VolunteerFilter {
        direction = direction == null ? Sort.Direction.ASC : direction;
    }
}

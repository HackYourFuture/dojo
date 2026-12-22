package nl.hackyourfuture.dojoserver.partner.organisation.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import nl.hackyourfuture.dojoserver.trainee.employmenthistory.EmploymentHistory;
import nl.hackyourfuture.dojoserver.trainee.profile.Trainee;

import java.util.List;

@Schema(description = "A trainee who works or worked at an organisation")
public record OrganisationTraineeResponse(
        @Schema(
                description = "Unique identifier of the trainee",
                example = "c9JoIbbD4x",
                requiredMode = Schema.RequiredMode.REQUIRED
        )
        String id,

        @Schema(
                description = "The display name of the trainee",
                example = "John Doe",
                requiredMode = Schema.RequiredMode.REQUIRED
        )
        String name,

        @Schema(
                description = "Helper for the client to build a unique path to use in client routing.",
                example = "/trainee/john-doe_c9JoIbbD4x",
                requiredMode = Schema.RequiredMode.REQUIRED
        )
        String profilePath,

        @Schema(
                description = "The URL to a smaller version of the trainee profile picture",
                example = "/api/trainees/TRAINEEID/picture/PICTUREID/thumbnail",
                requiredMode = Schema.RequiredMode.REQUIRED,
                nullable = true
        )
        String thumbnailUrl,

        @Schema(
                description = "The title of the trainee's latest job or internship at the organisation",
                example = "Junior Developer",
                requiredMode = Schema.RequiredMode.REQUIRED
        )
        String jobTitle,

        @Schema(
                description = "The year the trainee first started at the organisation",
                example = "2025",
                requiredMode = Schema.RequiredMode.REQUIRED
        )
        int startYear
) {
    // The employment is the trainee's at one organisation, the earliest first.
    public static OrganisationTraineeResponse from(Trainee trainee, List<EmploymentHistory> employment) {
        return new OrganisationTraineeResponse(
                trainee.getId(),
                trainee.getDisplayName(),
                trainee.getProfilePath(),
                trainee.getThumbnailUrl(),
                employment.getLast().getRole(),
                employment.getFirst().getStartDate().getYear());
    }
}

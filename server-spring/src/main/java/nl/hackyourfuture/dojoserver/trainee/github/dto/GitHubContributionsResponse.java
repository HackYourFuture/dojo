package nl.hackyourfuture.dojoserver.trainee.github.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDate;
import java.util.List;

@Schema(description = "The GitHub contribution calendar of a trainee over the last year")
public record GitHubContributionsResponse(
        @Schema(
                description = "The number of contributions in the last year",
                example = "412",
                requiredMode = Schema.RequiredMode.REQUIRED
        )
        int total,

        @Schema(description = "The weeks of the last year, oldest first", requiredMode = Schema.RequiredMode.REQUIRED)
        List<Week> weeks
) {
    @Schema(name = "GitHubContributionWeek", description = "One week of the contribution calendar")
    public record Week(
            @Schema(
                    description = "The first day of the week",
                    example = "2026-11-29",
                    requiredMode = Schema.RequiredMode.REQUIRED
            )
            LocalDate firstDay,

            @Schema(description = "The days of the week, oldest first", requiredMode = Schema.RequiredMode.REQUIRED)
            List<Day> days
    ) {
    }

    @Schema(name = "GitHubContributionDay", description = "One day of the contribution calendar")
    public record Day(
            @Schema(description = "The date", example = "2026-12-02", requiredMode = Schema.RequiredMode.REQUIRED)
            LocalDate date,

            @Schema(
                    description = "The number of contributions on this day",
                    example = "3",
                    requiredMode = Schema.RequiredMode.REQUIRED
            )
            int count,

            @Schema(
                    description = "How GitHub shades the day, from 0 for no contributions to 4 for the most",
                    example = "2",
                    requiredMode = Schema.RequiredMode.REQUIRED
            )
            int level
    ) {
    }
}

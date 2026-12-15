package nl.hackyourfuture.dojoserver.partner.organisation.dto;

import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import nl.hackyourfuture.dojoserver.partner.organisation.OrganisationStatus;
import nl.hackyourfuture.dojoserver.partner.organisation.PartnershipType;
import org.springframework.data.domain.Sort;

import java.util.List;

/** The organisation list's filters and order, read from the query string by the list and its exports. */
public record OrganisationFilter(
        @Parameter(description = "Only organisations the search finds for these words: by name, website or"
                + " notes, close spellings included", example = "adyen")
        @Size(max = 100)
        String q,

        @Parameter(description = "Only organisations with one of these statuses")
        List<OrganisationStatus> status,

        @Parameter(description = "Only organisations that at least one of these users is responsible for",
                example = "WTh1qLhy3K")
        List<String> responsibleId,

        @Parameter(description = "Only organisations with at least one of these partnership types")
        List<PartnershipType> partnership,

        @Parameter(description = "Only organisations whose city is in one of these provinces, by their English name",
                example = "North Holland")
        List<String> province,

        @Parameter(description = "The direction to order the names in")
        @Schema(defaultValue = "ASC")
        Sort.Direction direction
) {
    public OrganisationFilter {
        direction = direction == null ? Sort.Direction.ASC : direction;
    }
}

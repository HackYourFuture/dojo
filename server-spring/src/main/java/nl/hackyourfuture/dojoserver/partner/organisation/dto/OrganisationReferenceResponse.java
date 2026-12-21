package nl.hackyourfuture.dojoserver.partner.organisation.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import nl.hackyourfuture.dojoserver.partner.organisation.Organisation;

@Schema(description = "An organisation, as embedded in another record")
public record OrganisationReferenceResponse(
        @Schema(
                description = "Unique identifier of the organisation",
                example = "Xk2pQ9rTbW",
                requiredMode = Schema.RequiredMode.REQUIRED
        )
        String id,

        @Schema(
                description = "The name of the organisation",
                example = "Acme B.V.",
                requiredMode = Schema.RequiredMode.REQUIRED
        )
        String name,

        @Schema(
                description = "Helper for the client to build a unique path to use in client routing.",
                example = "/organisation/acme-b-v_Xk2pQ9rTbW",
                requiredMode = Schema.RequiredMode.REQUIRED
        )
        String profilePath,

        @Schema(
                description = "The URL to a smaller version of the organisation's logo",
                example = "/api/organisations/ORGANISATIONID/picture/PICTUREID/thumbnail",
                requiredMode = Schema.RequiredMode.REQUIRED,
                nullable = true
        )
        String thumbnailUrl
) {
    /** Null for a record that is not linked to an organisation. */
    public static OrganisationReferenceResponse from(Organisation organisation) {
        if (organisation == null) {
            return null;
        }
        return new OrganisationReferenceResponse(
                organisation.getId(),
                organisation.getName(),
                organisation.getProfilePath(),
                organisation.getThumbnailUrl());
    }
}

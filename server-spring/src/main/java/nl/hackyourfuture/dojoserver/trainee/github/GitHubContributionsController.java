package nl.hackyourfuture.dojoserver.trainee.github;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import nl.hackyourfuture.dojoserver.shared.DojoError;
import nl.hackyourfuture.dojoserver.trainee.github.dto.GitHubContributionsResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/trainees/{traineeId}/github-contributions")
@RequiredArgsConstructor
@Tag(name = "Trainee GitHub activity", description = "The contribution calendar of a trainee's GitHub account.")
public class GitHubContributionsController {

    private final GitHubContributionsService gitHubContributionsService;

    @GetMapping
    @Operation(summary = "Get the GitHub contributions of a trainee",
            description = "Returns the contribution calendar of the trainee's GitHub account over the last year.")
    @ApiResponse(responseCode = "200", description = "The contribution calendar of the trainee")
    @ApiResponse(
            responseCode = "404",
            description = "The trainee id was not found, the trainee has no GitHub handle, or GitHub does not "
                    + "know the handle",
            content = @Content(schema = @Schema(implementation = DojoError.class))
    )
    @ApiResponse(
            responseCode = "502",
            description = "GitHub could not be reached, or the GitHub token is not configured",
            content = @Content(schema = @Schema(implementation = DojoError.class))
    )
    public GitHubContributionsResponse getContributions(
            @Parameter(description = "ID of the trainee", example = "HpOjvmwXsL")
            @PathVariable
            String traineeId) {
        return gitHubContributionsService.getContributions(traineeId);
    }
}

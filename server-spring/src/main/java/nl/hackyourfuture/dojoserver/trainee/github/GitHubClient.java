package nl.hackyourfuture.dojoserver.trainee.github;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import nl.hackyourfuture.dojoserver.shared.exception.DojoBadGatewayException;
import nl.hackyourfuture.dojoserver.shared.exception.DojoNotFoundException;
import nl.hackyourfuture.dojoserver.trainee.github.dto.GitHubContributionsResponse;
import nl.hackyourfuture.dojoserver.trainee.github.dto.GitHubContributionsResponse.Day;
import nl.hackyourfuture.dojoserver.trainee.github.dto.GitHubContributionsResponse.Week;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tools.jackson.databind.JsonNode;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/** Calls the GitHub API with Dojo's token. One public method per thing we ask GitHub. */
@Service
@RequiredArgsConstructor
@Slf4j
public class GitHubClient {
    private static final String GRAPHQL_URI = "https://api.github.com/graphql";

    private static final String CONTRIBUTIONS_QUERY = """
            query($login: String!) {
              user(login: $login) {
                contributionsCollection {
                  contributionCalendar {
                    totalContributions
                    weeks { firstDay contributionDays { date contributionCount contributionLevel } }
                  }
                }
              }
            }
            """;
    // GitHub's names for the shades of a day, lightest first. The position is the level we return.
    private static final List<String> CONTRIBUTION_LEVELS =
            List.of("NONE", "FIRST_QUARTILE", "SECOND_QUARTILE", "THIRD_QUARTILE", "FOURTH_QUARTILE");

    private final GitHubProperties gitHubProperties;
    private final RestClient restClient;

    /** The contribution calendar of an account over the last year, the green squares on its profile. */
    public GitHubContributionsResponse getContributions(String handle) {
        JsonNode data = query(CONTRIBUTIONS_QUERY, Map.of("login", handle));
        if (!data.hasNonNull("user")) {
            throw new DojoNotFoundException("The GitHub account was not found");
        }

        JsonNode calendar = data.path("user").path("contributionsCollection").path("contributionCalendar");
        return new GitHubContributionsResponse(
                calendar.path("totalContributions").asInt(),
                calendar.path("weeks").valueStream().map(GitHubClient::toWeek).toList());
    }

    private static Week toWeek(JsonNode week) {
        return new Week(
                LocalDate.parse(week.path("firstDay").asString()),
                week.path("contributionDays").valueStream().map(GitHubClient::toDay).toList());
    }

    private static Day toDay(JsonNode day) {
        return new Day(
                LocalDate.parse(day.path("date").asString()),
                day.path("contributionCount").asInt(),
                CONTRIBUTION_LEVELS.indexOf(day.path("contributionLevel").asString()));
    }

    /** Runs a GraphQL query and returns the "data" of the answer. */
    private JsonNode query(String query, Map<String, Object> variables) {
        if (!gitHubProperties.isConfigured()) {
            throw new DojoBadGatewayException("The GitHub token is not configured");
        }

        JsonNode response;
        try {
            response = restClient.post()
                    .uri(GRAPHQL_URI)
                    .headers(headers -> headers.setBearerAuth(gitHubProperties.token()))
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("query", query, "variables", variables))
                    .retrieve()
                    .body(JsonNode.class);
        } catch (RestClientException ex) {
            log.warn("The GitHub request failed: {}", ex.getMessage());
            throw new DojoBadGatewayException("GitHub could not be reached");
        }

        // A failed query, such as one over the rate limit, is a 200 with "errors" and no "data".
        if (response == null || !response.hasNonNull("data")) {
            log.warn("GitHub returned no data: {}", response);
            throw new DojoBadGatewayException("GitHub could not be reached");
        }
        return response.path("data");
    }
}

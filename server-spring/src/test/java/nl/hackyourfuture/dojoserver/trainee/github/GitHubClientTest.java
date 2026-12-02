package nl.hackyourfuture.dojoserver.trainee.github;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withUnauthorizedRequest;

import nl.hackyourfuture.dojoserver.shared.exception.DojoBadGatewayException;
import nl.hackyourfuture.dojoserver.shared.exception.DojoNotFoundException;
import nl.hackyourfuture.dojoserver.trainee.github.dto.GitHubContributionsResponse;
import nl.hackyourfuture.dojoserver.trainee.github.dto.GitHubContributionsResponse.Day;
import nl.hackyourfuture.dojoserver.trainee.github.dto.GitHubContributionsResponse.Week;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.time.LocalDate;
import java.util.List;

public class GitHubClientTest {

    private static final String GRAPHQL_URI = "https://api.github.com/graphql";

    private final RestClient.Builder restClientBuilder = RestClient.builder();
    private final MockRestServiceServer mockRestClient = MockRestServiceServer.bindTo(restClientBuilder).build();
    private final GitHubProperties gitHubProperties = new GitHubProperties("github_token_4kZqW");

    @Test
    void getContributionsSuccess() {
        // Arrange
        mockRestClient.expect(requestTo(GRAPHQL_URI))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer github_token_4kZqW"))
                .andExpect(jsonPath("$.variables.login").value("janedoe"))
                .andRespond(withSuccess("""
                        {"data": {"user": {"contributionsCollection": {"contributionCalendar": {
                          "totalContributions": 9,
                          "weeks": [
                            {"firstDay": "2026-11-28", "contributionDays": [
                              {"date": "2026-11-28", "contributionCount": 0, "contributionLevel": "NONE"}]},
                            {"firstDay": "2026-11-29", "contributionDays": [
                              {"date": "2026-11-29", "contributionCount": 1, "contributionLevel": "FIRST_QUARTILE"},
                              {"date": "2026-11-30", "contributionCount": 8, "contributionLevel": "FOURTH_QUARTILE"}]}
                          ]}}}}}
                        """, MediaType.APPLICATION_JSON));

        // Act
        var client = new GitHubClient(gitHubProperties, restClientBuilder.build());
        GitHubContributionsResponse contributions = client.getContributions("janedoe");

        // Assert
        assertThat(contributions).isEqualTo(new GitHubContributionsResponse(9, List.of(
                new Week(LocalDate.of(2026, 11, 28), List.of(new Day(LocalDate.of(2026, 11, 28), 0, 0))),
                new Week(LocalDate.of(2026, 11, 29), List.of(
                        new Day(LocalDate.of(2026, 11, 29), 1, 1),
                        new Day(LocalDate.of(2026, 11, 30), 8, 4))))));
        mockRestClient.verify();
    }

    @Test
    void getContributionsUnknownAccount() {
        // Arrange - GitHub answers 200 with a null user.
        mockRestClient.expect(requestTo(GRAPHQL_URI))
                .andRespond(withSuccess("""
                        {"data": {"user": null}, "errors": [{"type": "NOT_FOUND", "path": ["user"],
                         "message": "Could not resolve to a User with the login of 'janedoe'."}]}
                        """, MediaType.APPLICATION_JSON));

        // Act
        var client = new GitHubClient(gitHubProperties, restClientBuilder.build());

        // Assert
        assertThatThrownBy(() -> client.getContributions("janedoe")).isInstanceOf(DojoNotFoundException.class);
        mockRestClient.verify();
    }

    @Test
    void getContributionsErrorWithoutData() {
        // Arrange - a rate limit is also a 200, but without "data".
        mockRestClient.expect(requestTo(GRAPHQL_URI))
                .andRespond(withSuccess("""
                        {"errors": [{"type": "RATE_LIMITED", "message": "API rate limit exceeded"}]}
                        """, MediaType.APPLICATION_JSON));

        // Act
        var client = new GitHubClient(gitHubProperties, restClientBuilder.build());

        // Assert
        assertThatThrownBy(() -> client.getContributions("janedoe")).isInstanceOf(DojoBadGatewayException.class);
        mockRestClient.verify();
    }

    @Test
    void getContributionsErrorResponse() {
        // Arrange - what a wrong or expired token gets.
        mockRestClient.expect(requestTo(GRAPHQL_URI)).andRespond(withUnauthorizedRequest());

        // Act
        var client = new GitHubClient(gitHubProperties, restClientBuilder.build());

        // Assert
        assertThatThrownBy(() -> client.getContributions("janedoe")).isInstanceOf(DojoBadGatewayException.class);
        mockRestClient.verify();
    }

    @Test
    void getContributionsWithoutToken() {
        // Act - no request is expected, so any call to GitHub fails the test.
        var client = new GitHubClient(new GitHubProperties(""), restClientBuilder.build());

        // Assert
        assertThatThrownBy(() -> client.getContributions("janedoe")).isInstanceOf(DojoBadGatewayException.class);
        mockRestClient.verify();
    }
}

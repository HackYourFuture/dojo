package nl.hackyourfuture.dojoserver.trainee.github;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import nl.hackyourfuture.dojoserver.shared.RandomUtils;
import nl.hackyourfuture.dojoserver.shared.exception.DojoBadGatewayException;
import nl.hackyourfuture.dojoserver.trainee.github.dto.GitHubContributionsResponse;
import nl.hackyourfuture.dojoserver.trainee.github.dto.GitHubContributionsResponse.Day;
import nl.hackyourfuture.dojoserver.trainee.github.dto.GitHubContributionsResponse.Week;
import nl.hackyourfuture.dojoserver.trainee.profile.JobPath;
import nl.hackyourfuture.dojoserver.trainee.profile.LearningStatus;
import nl.hackyourfuture.dojoserver.trainee.profile.Track;
import nl.hackyourfuture.dojoserver.trainee.profile.Trainee;
import nl.hackyourfuture.dojoserver.trainee.profile.TraineeRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

/**
 * The contribution calendar over MockMvc, with GitHub mocked. Every test uses a handle of its own,
 * because the cache of the service lives as long as the Spring context.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@WithMockUser
public class GitHubContributionsEndpointTest {

    private static final GitHubContributionsResponse CONTRIBUTIONS = new GitHubContributionsResponse(3,
            List.of(new Week(LocalDate.of(2026, 11, 29), List.of(new Day(LocalDate.of(2026, 11, 29), 3, 2)))));

    @Autowired
    private MockMvcTester mvc;
    @Autowired
    private TraineeRepository traineeRepository;
    @MockitoBean
    private GitHubClient gitHubClient;

    private final String handle = "Dojo-Test-" + RandomUtils.generateRandomId();

    @Test
    void returnsTheContributionsOfTheHandle() {
        Trainee trainee = traineeRepository.save(trainee(handle));
        when(gitHubClient.getContributions(handle)).thenReturn(CONTRIBUTIONS);

        MvcTestResult result = contributions(trainee.getId());

        assertThat(result).hasStatusOk();
        assertThat(result).bodyJson().extractingPath("$.total").isEqualTo(3);
        assertThat(result).bodyJson().extractingPath("$.weeks[0].firstDay").isEqualTo("2026-11-29");
        assertThat(result).bodyJson().extractingPath("$.weeks[0].days[0].date").isEqualTo("2026-11-29");
        assertThat(result).bodyJson().extractingPath("$.weeks[0].days[0].count").isEqualTo(3);
        assertThat(result).bodyJson().extractingPath("$.weeks[0].days[0].level").isEqualTo(2);
    }

    @Test
    void aSecondRequestDoesNotCallGitHubAgain() {
        Trainee trainee = traineeRepository.save(trainee(handle));
        when(gitHubClient.getContributions(handle)).thenReturn(CONTRIBUTIONS);

        assertThat(contributions(trainee.getId())).hasStatusOk();
        assertThat(contributions(trainee.getId())).hasStatusOk();

        verify(gitHubClient, times(1)).getContributions(handle);
    }

    @Test
    void aFailureIsNotKept() {
        Trainee trainee = traineeRepository.save(trainee(handle));
        when(gitHubClient.getContributions(handle))
                .thenThrow(new DojoBadGatewayException("GitHub could not be reached"))
                .thenReturn(CONTRIBUTIONS);

        assertThat(contributions(trainee.getId())).hasStatus(502);
        assertThat(contributions(trainee.getId())).hasStatusOk();
    }

    @Test
    void aTraineeWithoutAHandleIsNotFound() {
        Trainee trainee = traineeRepository.save(trainee(null));

        assertThat(contributions(trainee.getId())).hasStatus(404);
        verifyNoInteractions(gitHubClient);
    }

    @Test
    void anUnknownTraineeIsNotFound() {
        assertThat(contributions("nosuchid00")).hasStatus(404);
        verifyNoInteractions(gitHubClient);
    }

    private MvcTestResult contributions(String traineeId) {
        return mvc.get().uri("/api/trainees/{traineeId}/github-contributions", traineeId).exchange();
    }

    private static Trainee trainee(String githubHandle) {
        return Trainee.builder()
                .id(RandomUtils.generateRandomId())
                .firstName("Ann")
                .lastName("Coder")
                .email(RandomUtils.generateRandomId() + "@example.org")
                .githubHandle(githubHandle)
                .startCohort(9001)
                .track(Track.CORE_PROGRAM)
                .learningStatus(LearningStatus.STUDYING)
                .jobPath(JobPath.NOT_GRADUATED)
                .build();
    }
}

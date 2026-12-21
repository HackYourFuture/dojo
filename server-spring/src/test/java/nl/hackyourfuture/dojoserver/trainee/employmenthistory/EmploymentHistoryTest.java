package nl.hackyourfuture.dojoserver.trainee.employmenthistory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.verify;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;

import nl.hackyourfuture.dojoserver.admin.user.User;
import nl.hackyourfuture.dojoserver.admin.user.UserRepository;
import nl.hackyourfuture.dojoserver.authentication.token.TokenService;
import nl.hackyourfuture.dojoserver.authentication.token.TokenType;
import nl.hackyourfuture.dojoserver.partner.organisation.Organisation;
import nl.hackyourfuture.dojoserver.partner.organisation.OrganisationRepository;
import nl.hackyourfuture.dojoserver.partner.organisation.OrganisationStatus;
import nl.hackyourfuture.dojoserver.shared.RandomUtils;
import nl.hackyourfuture.dojoserver.slack.SlackClient;
import nl.hackyourfuture.dojoserver.trainee.profile.JobPath;
import nl.hackyourfuture.dojoserver.trainee.profile.LearningStatus;
import nl.hackyourfuture.dojoserver.trainee.profile.Track;
import nl.hackyourfuture.dojoserver.trainee.profile.Trainee;
import nl.hackyourfuture.dojoserver.trainee.profile.TraineeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

/**
 * The organisation of an employment record over MockMvc. Transactional, because it runs against the local development
 * database. Slack is mocked so nothing is posted. Create reads the caller, so it signs in with a real token.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@WithMockUser
class EmploymentHistoryTest {

    private static final String EMPLOYMENT_HISTORY = "/api/trainees/{traineeId}/employment-history";

    @Autowired
    private MockMvcTester mvc;
    @Autowired
    private EmploymentHistoryRepository employmentHistoryRepository;
    @Autowired
    private TraineeRepository traineeRepository;
    @Autowired
    private OrganisationRepository organisationRepository;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private TokenService tokenService;
    @MockitoBean
    private SlackClient slackClient;

    private Trainee trainee;
    private Organisation acme;
    private String token;

    @BeforeEach
    void givenATraineeAnOrganisationAndASignedInUser() {
        trainee = traineeRepository.save(Trainee.builder()
                .id(RandomUtils.generateRandomId())
                .firstName("Ann")
                .lastName("Doe")
                .email(RandomUtils.generateRandomId() + "@example.org")
                .startCohort(9001)
                .track(Track.CORE_PROGRAM)
                .learningStatus(LearningStatus.GRADUATED)
                .jobPath(JobPath.TECH_JOB)
                .build());
        acme = organisationRepository.save(Organisation.builder()
                .id(RandomUtils.generateRandomId())
                .name("Acme")
                .status(OrganisationStatus.ACTIVE)
                .build());
        User user = userRepository.save(User.builder()
                .id(RandomUtils.generateRandomId())
                .email(RandomUtils.generateRandomId() + "@example.org")
                .name("Reporter")
                .isActive(true)
                .build());
        token = tokenService.issue(user, TokenType.API_TOKEN).plaintextToken();
    }

    @Test
    void createLinksTheOrganisation() {
        MvcTestResult result = post(body("\"" + acme.getId() + "\""));

        assertThat(result).hasStatus(201);
        assertThat(result).bodyJson().extractingPath("$.organisation.id").isEqualTo(acme.getId());
        assertThat(result).bodyJson().extractingPath("$.organisation.profilePath").isEqualTo(acme.getProfilePath());
        assertThat(result).bodyJson().extractingPath("$.companyName").isEqualTo("Acme");
        verify(slackClient).sendNotification(contains("| Acme | Developer |"));
    }

    @Test
    void aMissingOrUnknownOrganisationIsRejected() {
        EmploymentHistory job = employmentHistoryRepository.save(jobWithoutALink());
        String unknown = RandomUtils.generateRandomId();

        for (String organisationId : new String[]{"null", "\" \"", "\"" + unknown + "\""}) {
            assertThat(post(body(organisationId))).hasStatus(400);
            assertThat(put(job.getId(), body(organisationId))).hasStatus(400);
        }
        assertThat(post(body("\"" + unknown + "\""))).bodyJson().extractingPath("$.error")
                .isEqualTo("The organisation with id '" + unknown + "' does not exist.");
    }

    @Test
    void aJobWithoutALinkShowsItsTextUntilAnOrganisationIsPicked() {
        EmploymentHistory job = employmentHistoryRepository.save(jobWithoutALink());

        MvcTestResult before = mvc.get().uri(EMPLOYMENT_HISTORY, trainee.getId()).exchange();
        assertThat(before).bodyJson().extractingPath("$[0].organisation").isNull();
        assertThat(before).bodyJson().extractingPath("$[0].companyName").isEqualTo("Acme BV");

        MvcTestResult updated = put(job.getId(), body("\"" + acme.getId() + "\""));
        assertThat(updated).hasStatusOk();
        assertThat(updated).bodyJson().extractingPath("$.organisation.id").isEqualTo(acme.getId());
        assertThat(updated).bodyJson().extractingPath("$.companyName").isEqualTo("Acme");
    }

    private MvcTestResult post(String body) {
        return mvc.post().uri(EMPLOYMENT_HISTORY, trainee.getId()).header(AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(body).exchange();
    }

    private MvcTestResult put(String id, String body) {
        return mvc.put().uri(EMPLOYMENT_HISTORY + "/{id}", trainee.getId(), id)
                .contentType(MediaType.APPLICATION_JSON).content(body).exchange();
    }

    // The organisation id as JSON, so it can also be null.
    private static String body(String organisationId) {
        return """
                {"type": "JOB", "organisationId": %s, "role": "Developer", "startDate": "2025-01-01",
                 "feeCollected": false}
                """.formatted(organisationId);
    }

    private EmploymentHistory jobWithoutALink() {
        return EmploymentHistory.builder()
                .id(RandomUtils.generateRandomId())
                .traineeId(trainee.getId())
                .type(EmploymentType.JOB)
                .companyName("Acme BV")
                .role("Developer")
                .startDate(LocalDate.of(2025, 1, 1))
                .feeCollected(false)
                .build();
    }
}

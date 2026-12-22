package nl.hackyourfuture.dojoserver.partner.organisation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;

import com.jayway.jsonpath.JsonPath;
import jakarta.persistence.EntityManager;
import nl.hackyourfuture.dojoserver.admin.user.User;
import nl.hackyourfuture.dojoserver.admin.user.UserRepository;
import nl.hackyourfuture.dojoserver.authentication.token.TokenService;
import nl.hackyourfuture.dojoserver.authentication.token.TokenType;
import nl.hackyourfuture.dojoserver.filestorage.FileStorageService;
import nl.hackyourfuture.dojoserver.geo.City;
import nl.hackyourfuture.dojoserver.geo.CityRepository;
import nl.hackyourfuture.dojoserver.partner.contactperson.ContactPerson;
import nl.hackyourfuture.dojoserver.partner.contactperson.ContactPersonRepository;
import nl.hackyourfuture.dojoserver.partner.organisation.dto.OrganisationResponse;
import nl.hackyourfuture.dojoserver.shared.RandomUtils;
import nl.hackyourfuture.dojoserver.slack.SlackClient;
import nl.hackyourfuture.dojoserver.trainee.employmenthistory.EmploymentHistory;
import nl.hackyourfuture.dojoserver.trainee.employmenthistory.EmploymentHistoryRepository;
import nl.hackyourfuture.dojoserver.trainee.employmenthistory.EmploymentType;
import nl.hackyourfuture.dojoserver.trainee.profile.JobPath;
import nl.hackyourfuture.dojoserver.trainee.profile.LearningStatus;
import nl.hackyourfuture.dojoserver.trainee.profile.Track;
import nl.hackyourfuture.dojoserver.trainee.profile.Trainee;
import nl.hackyourfuture.dojoserver.trainee.profile.TraineeRepository;
import nl.hackyourfuture.dojoserver.volunteer.Volunteer;
import nl.hackyourfuture.dojoserver.volunteer.VolunteerRepository;
import nl.hackyourfuture.dojoserver.volunteer.VolunteerStatus;
import org.assertj.core.api.InstanceOfAssertFactories;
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

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The organisation endpoints over MockMvc. Transactional, because it runs against the local development database,
 * whose own organisations share the list with the seeded ones. Storage is mocked because CI has no S3, and Slack
 * so nothing is posted. Create and delete read the caller, so they sign in with a real token.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@WithMockUser
class OrganisationEndpointTest {

    private static final String ORGANISATIONS = "/api/organisations";

    @Autowired
    private MockMvcTester mvc;
    @Autowired
    private OrganisationRepository organisationRepository;
    @Autowired
    private ContactPersonRepository contactPersonRepository;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private VolunteerRepository volunteerRepository;
    @Autowired
    private TraineeRepository traineeRepository;
    @Autowired
    private EmploymentHistoryRepository employmentHistoryRepository;
    @Autowired
    private CityRepository cityRepository;
    @Autowired
    private TokenService tokenService;
    @Autowired
    private EntityManager entityManager;
    @MockitoBean
    private FileStorageService fileStorageService;
    @MockitoBean
    private SlackClient slackClient;

    private User user;
    private String token;

    @BeforeEach
    void givenASignedInUser() {
        user = userRepository.save(user("Reporter"));
        token = tokenService.issue(user, TokenType.API_TOKEN).plaintextToken();
    }

    // ------------------------------------------------------------------ create

    @Test
    void createReturnsTheOrganisationWithItsIdAndPath() {
        MvcTestResult result = post("""
                {"name": "  Acme B.V. ", "websiteUrl": "https://acme.example", "status": "NEVER_ENGAGED"}
                """);

        assertThat(result).hasStatus(201);
        assertThat(result).bodyJson().convertTo(OrganisationResponse.class).satisfies(created -> {
            assertThat(created.name()).isEqualTo("Acme B.V.");
            assertThat(created.status()).isEqualTo(OrganisationStatus.NEVER_ENGAGED);
            assertThat(created.websiteUrl()).isEqualTo("https://acme.example");
            assertThat(created.pictureUrl()).isNull();
            assertThat(created.thumbnailUrl()).isNull();
            assertThat(created.profilePath()).isEqualTo("/organisation/acme-b-v_" + created.id());
            assertThat(organisationRepository.findById(created.id())).isPresent();
            verify(slackClient).sendNotification(contains(created.profilePath()));
        });
    }

    @Test
    void createRejectsAMissingNameOrStatus() {
        assertThat(post("""
                {"status": "ACTIVE"}
                """)).hasStatus(400);
        assertThat(post("""
                {"name": "  ", "status": "ACTIVE"}
                """)).hasStatus(400);
        assertThat(post("""
                {"name": "Acme"}
                """)).hasStatus(400);
    }

    @Test
    void createRejectsAnUnknownStatus() {
        assertThat(post("""
                {"name": "Acme", "status": "prospect"}
                """)).hasStatus(400);
    }

    @Test
    void createRejectsInvalidUrls() {
        assertThat(post("""
                {"name": "Acme", "status": "ACTIVE", "websiteUrl": "acme.example"}
                """)).hasStatus(400);
        assertThat(post("""
                {"name": "Acme", "status": "ACTIVE", "websiteUrl": "javascript:alert(1)"}
                """)).hasStatus(400);
        assertThat(post("""
                {"name": "Acme", "status": "ACTIVE", "linkedinUrl": ""}
                """)).hasStatus(400);
    }

    // ------------------------------------------------------------------ read

    @Test
    void getReturnsTheOrganisation() {
        Organisation organisation = organisationRepository.save(organisation("Acme"));

        MvcTestResult result = mvc.get().uri(ORGANISATIONS + "/{id}", organisation.getId()).exchange();

        assertThat(result).hasStatusOk();
        assertThat(result).bodyJson().extractingPath("$.name").isEqualTo(organisation.getName());
        assertThat(result).bodyJson().extractingPath("$.status").isEqualTo("ACTIVE");
        assertThat(result).bodyJson().extractingPath("$.profilePath").isEqualTo(organisation.getProfilePath());
        assertThat(result).bodyJson().extractingPath("$.trainees").asArray().isEmpty();
        assertThat(result).bodyJson().extractingPath("$.volunteers").asArray().isEmpty();
    }

    @Test
    void theTraineesAndVolunteersOfTheOrganisationAreListed() {
        Organisation organisation = organisationRepository.save(organisation("Acme"));
        Organisation other = organisationRepository.save(organisation("Initech"));
        Trainee ann = givenTrainee("Ann");
        givenEmployment(ann, organisation, EmploymentType.JOB, "Developer", 2025);
        givenEmployment(ann, organisation, EmploymentType.INTERNSHIP, "Intern", 2023, LocalDate.of(2023, 6, 30));
        Trainee zed = givenTrainee("Zed");
        // The one that started first ended last.
        givenEmployment(zed, organisation, EmploymentType.INTERNSHIP, "Intern", 2024, LocalDate.of(2026, 6, 30));
        givenEmployment(zed, organisation, EmploymentType.JOB, "Tester", 2025, LocalDate.of(2025, 3, 31));
        givenEmployment(givenTrainee("Ömer"), organisation, EmploymentType.JOB, "Analyst", 2024);
        givenEmployment(givenTrainee("Dee"), other, EmploymentType.JOB, "Developer", 2024);
        givenVolunteer("Zoe", "Designer", VolunteerStatus.ACTIVE, organisation);
        givenVolunteer("adam", null, VolunteerStatus.STOPPED, organisation);
        givenVolunteer("Tom", null, VolunteerStatus.ACTIVE, other);

        MvcTestResult result = mvc.get().uri(ORGANISATIONS + "/{id}", organisation.getId()).exchange();

        assertThat(result).hasStatusOk();
        assertThat(result).bodyJson().extractingPath("$.trainees[*].name").asArray()
                .containsExactly("Ömer Doe", "Zed Doe", "Ann Doe");
        // Ann's title is that of the latest one, the start year that of the first.
        assertThat(result).bodyJson().extractingPath("$.trainees[*].jobTitle").asArray()
                .containsExactly("Analyst", "Tester", "Developer");
        assertThat(result).bodyJson().extractingPath("$.trainees[*].startYear").asArray()
                .containsExactly(2024, 2024, 2023);
        // Ömer and Ann have an open one, so they still work there.
        assertThat(result).bodyJson().extractingPath("$.trainees[*].endYear").asArray()
                .containsExactly(null, 2026, null);
        assertThat(result).bodyJson().extractingPath("$.trainees[2].profilePath").isEqualTo(ann.getProfilePath());
        assertThat(result).bodyJson().extractingPath("$.volunteers[*].name").asArray()
                .containsExactly("adam Roe", "Zoe Roe");
        assertThat(result).bodyJson().extractingPath("$.volunteers[*].jobTitle").asArray()
                .containsExactly(null, "Designer");

        // The client replaces its copy with the answer of an update, so the lists are in that one too.
        MvcTestResult updated = patch(organisation.getId(), """
                {"notes": "Hires interns."}
                """);

        assertThat(updated).bodyJson().extractingPath("$.trainees").asArray().hasSize(3);
        assertThat(updated).bodyJson().extractingPath("$.volunteers").asArray().hasSize(2);
    }

    @Test
    void anUnknownIdIsNotFound() {
        String unknown = RandomUtils.generateRandomId();

        assertThat(mvc.get().uri(ORGANISATIONS + "/{id}", unknown)).hasStatus(404);
        assertThat(patch(unknown, """
                {"status": "INACTIVE"}
                """)).hasStatus(404);
        assertThat(delete(unknown)).hasStatus(404);
    }

    // ------------------------------------------------------------------ update

    @Test
    void patchChangesOnlyTheKeysSentAndNullClearsOne() {
        Organisation organisation = organisation("Acme");
        organisation.setCity(cityRepository.save(city()));
        organisation.setNotes("Hires interns.");
        organisation.setPartnershipTypes(Set.of(PartnershipType.FUNDING));
        organisation.setResponsibleIds(List.of(user.getId()));
        organisationRepository.save(organisation);

        MvcTestResult result = patch(organisation.getId(), """
                {"status": "INACTIVE", "cityId": null}
                """);

        assertThat(result).hasStatusOk();
        assertThat(result).bodyJson().extractingPath("$.status").isEqualTo("INACTIVE");
        assertThat(result).bodyJson().extractingPath("$.city").isNull();
        assertThat(result).bodyJson().extractingPath("$.notes").isEqualTo("Hires interns.");
        assertThat(result).bodyJson().extractingPath("$.name").isEqualTo(organisation.getName());
        assertThat(result).bodyJson().extractingPath("$.partnershipTypes").asArray().containsExactly("FUNDING");
        assertThat(result).bodyJson().extractingPath("$.responsibles[*].id").asArray().containsExactly(user.getId());
    }

    @Test
    void patchValidatesTheMergedOrganisation() {
        Organisation organisation = organisationRepository.save(organisation("Acme"));

        assertThat(patch(organisation.getId(), """
                {"name": null}
                """)).hasStatus(400);
        assertThat(patch(organisation.getId(), """
                {"websiteUrl": "not a url"}
                """)).hasStatus(400);
        assertThat(patch(organisation.getId(), "{}")).hasStatus(400);
    }

    // ------------------------------------------------------------------ partnership types and responsibles

    @Test
    void createStoresThePartnershipTypesAndTheResponsiblesInOrder() {
        User other = userRepository.save(user("Other"));

        MvcTestResult result = post("""
                {"name": "Acme", "status": "ACTIVE", "partnershipTypes": ["EVENTS", "FUNDING", "EVENTS"],
                 "responsibleIds": ["%s", "%s", "%s"]}
                """.formatted(other.getId(), user.getId(), other.getId()));

        assertThat(result).hasStatus(201);
        // Each once: the types in declaration order, the responsibles in the order they were sent.
        assertThat(result).bodyJson().extractingPath("$.partnershipTypes").asArray()
                .containsExactly("FUNDING", "EVENTS");
        assertThat(result).bodyJson().extractingPath("$.responsibles[*].id").asArray()
                .containsExactly(other.getId(), user.getId());
        assertThat(result).bodyJson().extractingPath("$.responsibles[0].name").isEqualTo("Other");
    }

    @Test
    void invalidValuesInTheListsAreRejected() {
        Organisation organisation = organisationRepository.save(organisation("Acme"));

        assertThat(post("""
                {"name": "Acme", "status": "ACTIVE", "partnershipTypes": ["catering"]}
                """)).hasStatus(400);
        assertThat(patch(organisation.getId(), """
                {"partnershipTypes": [null]}
                """)).hasStatus(400);
        assertThat(patch(organisation.getId(), """
                {"responsibleIds": [null]}
                """)).hasStatus(400);
        assertThat(patch(organisation.getId(), """
                {"responsibleIds": "%s"}
                """.formatted(user.getId()))).hasStatus(400);
    }

    @Test
    void aResponsibleMustBeAUser() {
        Organisation organisation = organisationRepository.save(organisation("Acme"));
        String unknown = RandomUtils.generateRandomId();

        assertThat(post("""
                {"name": "Acme", "status": "ACTIVE", "responsibleIds": ["%s"]}
                """.formatted(unknown))).hasStatus(400);
        assertThat(patch(organisation.getId(), """
                {"responsibleIds": ["%s"]}
                """.formatted(unknown))).hasStatus(400);
    }

    @Test
    void patchReplacesThePartnershipTypesAndTheResponsiblesAndNullClearsThem() {
        Organisation organisation = organisation("Acme");
        organisation.setPartnershipTypes(Set.of(PartnershipType.FUNDING));
        organisation.setResponsibleIds(List.of(user.getId()));
        organisationRepository.save(organisation);
        User other = userRepository.save(user("Other"));

        MvcTestResult replaced = patch(organisation.getId(), """
                {"partnershipTypes": ["VOLUNTEER"], "responsibleIds": ["%s"]}
                """.formatted(other.getId()));

        assertThat(replaced).hasStatusOk();
        assertThat(replaced).bodyJson().extractingPath("$.partnershipTypes").asArray().containsExactly("VOLUNTEER");
        assertThat(replaced).bodyJson().extractingPath("$.responsibles[*].id").asArray()
                .containsExactly(other.getId());

        MvcTestResult cleared = patch(organisation.getId(), """
                {"partnershipTypes": null, "responsibleIds": null}
                """);

        assertThat(cleared).hasStatusOk();
        assertThat(cleared).bodyJson().extractingPath("$.partnershipTypes").asArray().isEmpty();
        assertThat(cleared).bodyJson().extractingPath("$.responsibles").asArray().isEmpty();
    }

    @Test
    void deletingAUserTakesThemOffTheOrganisationsTheyAreResponsibleFor() {
        User other = userRepository.save(user("Other"));
        Organisation organisation = organisation("Acme");
        organisation.setResponsibleIds(List.of(other.getId(), user.getId()));
        organisationRepository.saveAndFlush(organisation);

        assertThat(mvc.delete().uri("/api/admin/users/{id}", other.getId())).hasStatus(204);

        // The cleanup is a native update, which the loaded organisation doesn't see.
        entityManager.clear();
        assertThat(organisationRepository.findById(organisation.getId()).orElseThrow().getResponsibleIds())
                .containsExactly(user.getId());
    }

    @Test
    void aResponsibleWhoseUserIsGoneIsLeftOut() {
        Organisation organisation = organisation("Acme");
        organisation.setResponsibleIds(List.of(RandomUtils.generateRandomId(), user.getId()));
        organisationRepository.save(organisation);

        assertThat(mvc.get().uri(ORGANISATIONS + "/{id}", organisation.getId())).bodyJson()
                .extractingPath("$.responsibles[*].id").asArray().containsExactly(user.getId());
        // Only a changed list is checked, so the gone id doesn't block other changes.
        assertThat(patch(organisation.getId(), """
                {"cityId": "%s"}
                """.formatted(cityRepository.save(city()).getId()))).hasStatusOk();
    }

    // ------------------------------------------------------------------ city

    @Test
    void theCityIsSentAsItsIdAndReturnedWhole() {
        City city = cityRepository.save(city());

        MvcTestResult created = post("""
                {"name": "Acme", "status": "ACTIVE", "cityId": "%s"}
                """.formatted(city.getId()));

        assertThat(created).hasStatus(201);
        assertThat(created).bodyJson().extractingPath("$.city.id").isEqualTo(city.getId());
        assertThat(created).bodyJson().extractingPath("$.city.name").isEqualTo(city.getName());
        assertThat(created).bodyJson().extractingPath("$.city.province").isEqualTo("Utrecht");
        verify(slackClient).sendNotification(contains(city.getName()));

        byte[] body = created.getResponse().getContentAsByteArray();
        String id = JsonPath.read(new String(body, StandardCharsets.UTF_8), "$.id");
        Map<String, Object> summary = everySummary("ASC").stream()
                .filter(each -> id.equals(each.get("id")))
                .findFirst()
                .orElseThrow();
        assertThat(summary.get("city")).asInstanceOf(InstanceOfAssertFactories.MAP).containsEntry("id", city.getId());
    }

    @Test
    void anUnknownCityIsRejected() {
        Organisation organisation = organisationRepository.save(organisation("Acme"));
        String unknown = RandomUtils.generateRandomId();

        assertThat(post("""
                {"name": "Acme", "status": "ACTIVE", "cityId": "%s"}
                """.formatted(unknown))).hasStatus(400);
        assertThat(patch(organisation.getId(), """
                {"cityId": "%s"}
                """.formatted(unknown))).hasStatus(400);
    }

    // ------------------------------------------------------------------ delete

    @Test
    void deleteRemovesTheOrganisationItsContactPersonsAndItsLogo() {
        Organisation organisation = organisationRepository.save(organisation("Acme"));
        ContactPerson contactPerson = contactPersonRepository.save(ContactPerson.builder()
                .id(RandomUtils.generateRandomId())
                .organisationId(organisation.getId())
                .name("Jane Roe")
                .build());

        assertThat(delete(organisation.getId())).hasStatus(204);

        // The cascade runs in the database, so write the delete before asking it.
        organisationRepository.flush();
        assertThat(organisationRepository.existsById(organisation.getId())).isFalse();
        assertThat(contactPersonRepository.existsById(contactPerson.getId())).isFalse();
        verify(fileStorageService).deleteAllWithPrefix("images/organisations/" + organisation.getId() + "/");
        verify(slackClient).sendNotification(contains("Organisation deleted"));
    }

    @Test
    void anOrganisationAVolunteerOrTraineeWorksForCannotBeDeleted() {
        Organisation ofVolunteer = organisationRepository.save(organisation("Acme"));
        givenVolunteer("Jane", null, VolunteerStatus.ACTIVE, ofVolunteer);
        Organisation ofTrainee = organisationRepository.save(organisation("Initech"));
        givenEmployment(givenTrainee("Ann"), ofTrainee, EmploymentType.JOB, "Developer", 2025);

        for (Organisation linked : List.of(ofVolunteer, ofTrainee)) {
            MvcTestResult result = delete(linked.getId());
            assertThat(result).hasStatus(409);
            assertThat(result).bodyJson().extractingPath("$.error")
                    .isEqualTo("The organisation is still the company of a volunteer or a trainee.");
            assertThat(organisationRepository.existsById(linked.getId())).isTrue();
        }
        verifyNoInteractions(fileStorageService, slackClient);
    }

    // ------------------------------------------------------------------ list

    @Test
    void theListIsOrderedByNameIgnoringCaseInEitherDirection() {
        // The shared random prefix keeps local organisations from sorting between these three.
        String prefix = RandomUtils.generateRandomId();
        Organisation bravo = organisationRepository.save(organisation(prefix + " Bravo"));
        Organisation charlie = organisationRepository.save(organisation(prefix + " charlie"));
        Organisation alpha = organisationRepository.save(organisation(prefix + " alpha"));

        assertThat(ids(everySummary("ASC"))).containsSubsequence(alpha.getId(), bravo.getId(), charlie.getId());
        assertThat(ids(everySummary("DESC"))).containsSubsequence(charlie.getId(), bravo.getId(), alpha.getId());
    }

    @Test
    void theListCarriesTheSummaryFields() {
        Organisation organisation = organisation("Acme");
        organisation.setPictureId("IMGlogo0001");
        organisation.setNotes("Hires interns.");
        organisation.setPartnershipTypes(Set.of(PartnershipType.EVENTS));
        organisation.setResponsibleIds(List.of(user.getId()));
        organisationRepository.save(organisation);

        Map<String, Object> summary = everySummary("ASC").stream()
                .filter(candidate -> organisation.getId().equals(candidate.get("id")))
                .findFirst()
                .orElseThrow();

        assertThat(summary)
                .containsEntry("profilePath", organisation.getProfilePath())
                .containsEntry("thumbnailUrl", organisation.getThumbnailUrl())
                .containsEntry("status", "ACTIVE")
                .containsEntry("partnershipTypes", List.of("EVENTS"))
                .doesNotContainKeys("notes", "pictureUrl");
        assertThat(JsonPath.<List<Object>>read(summary, "$.responsibles[*].name")).containsExactly("Reporter");
    }

    @Test
    void pagingParametersOutOfBoundsAreRejected() {
        assertThat(list("?size=5001")).hasStatus(400);
        assertThat(list("?size=0")).hasStatus(400);
        assertThat(list("?page=-1")).hasStatus(400);
        assertThat(list("?direction=sideways")).hasStatus(400);
    }

    // ------------------------------------------------------------------ helpers

    // A random id and name, so it never matches a city that scripts/setup loaded.
    private City city() {
        String id = RandomUtils.generateRandomId();
        return City.builder()
                .id(id)
                .name("Stad " + id)
                .population(1)
                .province("Utrecht")
                .region("Midden-Utrecht")
                .latitude(52.09)
                .longitude(5.12)
                .build();
    }

    private void givenVolunteer(String firstName, String jobRole, VolunteerStatus status, Organisation organisation) {
        Volunteer volunteer = Volunteer.builder()
                .id(RandomUtils.generateRandomId())
                .firstName(firstName)
                .lastName("Roe")
                .email(RandomUtils.generateRandomId() + "@example.org")
                .status(status)
                .jobRole(jobRole)
                .build();
        volunteer.setOrganisation(organisation);
        volunteerRepository.save(volunteer);
    }

    private Trainee givenTrainee(String firstName) {
        return traineeRepository.save(Trainee.builder()
                .id(RandomUtils.generateRandomId())
                .firstName(firstName)
                .lastName("Doe")
                .email(RandomUtils.generateRandomId() + "@example.org")
                .startCohort(9001)
                .track(Track.CORE_PROGRAM)
                .learningStatus(LearningStatus.GRADUATED)
                .jobPath(JobPath.TECH_JOB)
                .build());
    }

    private void givenEmployment(Trainee trainee, Organisation organisation, EmploymentType type, String role,
            int startYear) {
        givenEmployment(trainee, organisation, type, role, startYear, null);
    }

    private void givenEmployment(Trainee trainee, Organisation organisation, EmploymentType type, String role,
            int startYear, LocalDate endDate) {
        EmploymentHistory employment = EmploymentHistory.builder()
                .id(RandomUtils.generateRandomId())
                .traineeId(trainee.getId())
                .type(type)
                .role(role)
                .startDate(LocalDate.of(startYear, 1, 1))
                .endDate(endDate)
                .feeCollected(false)
                .build();
        employment.setOrganisation(organisation);
        employmentHistoryRepository.save(employment);
    }

    private MvcTestResult post(String body) {
        return mvc.post().uri(ORGANISATIONS).header(AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(body).exchange();
    }

    private MvcTestResult delete(String id) {
        return mvc.delete().uri(ORGANISATIONS + "/{id}", id).header(AUTHORIZATION, "Bearer " + token).exchange();
    }

    private MvcTestResult patch(String id, String body) {
        return mvc.patch().uri(ORGANISATIONS + "/{id}", id).contentType(MediaType.APPLICATION_JSON).content(body)
                .exchange();
    }

    private MvcTestResult list(String query) {
        return mvc.get().uri(ORGANISATIONS + query).exchange();
    }

    // The whole list, page by page, because local organisations share the table with the seeded ones.
    private List<Map<String, Object>> everySummary(String direction) {
        List<Map<String, Object>> summaries = new ArrayList<>();
        for (int page = 0;; page++) {
            byte[] body = list("?direction=" + direction + "&size=100&page=" + page).getResponse()
                    .getContentAsByteArray();
            List<Map<String, Object>> content = JsonPath.read(new String(body, StandardCharsets.UTF_8), "$.content");
            if (content.isEmpty()) {
                return summaries;
            }
            summaries.addAll(content);
        }
    }

    private static List<Object> ids(List<Map<String, Object>> summaries) {
        return summaries.stream().map(summary -> summary.get("id")).toList();
    }

    private static User user(String name) {
        return User.builder()
                .id(RandomUtils.generateRandomId())
                .email(RandomUtils.generateRandomId() + "@example.org")
                .name(name)
                .isActive(true)
                .build();
    }

    private static Organisation organisation(String name) {
        return Organisation.builder()
                .id(RandomUtils.generateRandomId())
                .name(name)
                .status(OrganisationStatus.ACTIVE)
                .build();
    }
}

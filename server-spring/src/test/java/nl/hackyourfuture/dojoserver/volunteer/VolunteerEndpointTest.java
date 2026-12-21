package nl.hackyourfuture.dojoserver.volunteer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;

import com.jayway.jsonpath.JsonPath;
import nl.hackyourfuture.dojoserver.admin.user.User;
import nl.hackyourfuture.dojoserver.admin.user.UserRepository;
import nl.hackyourfuture.dojoserver.authentication.token.TokenService;
import nl.hackyourfuture.dojoserver.authentication.token.TokenType;
import nl.hackyourfuture.dojoserver.filestorage.FileStorageService;
import nl.hackyourfuture.dojoserver.partner.organisation.Organisation;
import nl.hackyourfuture.dojoserver.partner.organisation.OrganisationRepository;
import nl.hackyourfuture.dojoserver.partner.organisation.OrganisationStatus;
import nl.hackyourfuture.dojoserver.shared.RandomUtils;
import nl.hackyourfuture.dojoserver.shared.model.Gender;
import nl.hackyourfuture.dojoserver.slack.SlackClient;
import nl.hackyourfuture.dojoserver.volunteer.dto.VolunteerResponse;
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
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The volunteer endpoints over MockMvc. Transactional, because it runs against the local development database, whose
 * own volunteers share the list with the seeded ones. Storage is mocked because CI has no S3, and Slack so nothing is
 * posted. Create, update and delete read the caller, so all three sign in with a real token.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@WithMockUser
class VolunteerEndpointTest {

    private static final String VOLUNTEERS = "/api/volunteers";

    @Autowired
    private MockMvcTester mvc;
    @Autowired
    private VolunteerRepository volunteerRepository;
    @Autowired
    private OrganisationRepository organisationRepository;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private TokenService tokenService;
    @Autowired
    private ObjectMapper objectMapper;
    @MockitoBean
    private FileStorageService fileStorageService;
    @MockitoBean
    private SlackClient slackClient;

    private String token;

    @BeforeEach
    void givenASignedInUser() {
        User user = userRepository.save(User.builder()
                .id(RandomUtils.generateRandomId())
                .email(RandomUtils.generateRandomId() + "@example.org")
                .name("Reporter")
                .isActive(true)
                .build());
        token = tokenService.issue(user, TokenType.API_TOKEN).plaintextToken();
    }

    // ------------------------------------------------------------------ create

    @Test
    void createReturnsTheVolunteerWithItsIdAndPath() {
        String email = RandomUtils.generateRandomId() + "@Example.ORG";
        Organisation acme = organisationRepository.save(organisation("Acme B.V."));

        MvcTestResult result = post("""
                {"firstName": "  Jane ", "lastName": " Roe ", "gender": "NON_BINARY", "pronouns": " They/them ",
                 "isRemote": true, "organisationId": " %s ", "jobRole": " Developer ", "email": " %s ",
                 "phone": " +31612345678 ", "githubHandle": " janeroe ", "slackId": " U068AQ9G99F ",
                 "linkedinUrl": " https://linkedin.com/in/jane-roe ", "status": "ACTIVE", "notes": " Mentors. "}
                """.formatted(acme.getId(), email));

        assertThat(result).hasStatus(201);
        assertThat(result).bodyJson().convertTo(VolunteerResponse.class).satisfies(created -> {
            // Every field lands in its own place, stripped.
            assertThat(created.firstName()).isEqualTo("Jane");
            assertThat(created.lastName()).isEqualTo("Roe");
            assertThat(created.gender()).isEqualTo(Gender.NON_BINARY);
            assertThat(created.pronouns()).isEqualTo("They/them");
            assertThat(created.isRemote()).isTrue();
            assertThat(created.companyName()).isEqualTo("Acme B.V.");
            assertThat(created.organisation().id()).isEqualTo(acme.getId());
            assertThat(created.organisation().name()).isEqualTo("Acme B.V.");
            assertThat(created.organisation().profilePath()).isEqualTo(acme.getProfilePath());
            assertThat(created.jobRole()).isEqualTo("Developer");
            assertThat(created.email()).isEqualTo(email.toLowerCase(Locale.ROOT));
            assertThat(created.phone()).isEqualTo("+31612345678");
            assertThat(created.githubHandle()).isEqualTo("janeroe");
            assertThat(created.slackId()).isEqualTo("U068AQ9G99F");
            assertThat(created.linkedinUrl()).isEqualTo("https://linkedin.com/in/jane-roe");
            assertThat(created.status()).isEqualTo(VolunteerStatus.ACTIVE);
            assertThat(created.notes()).isEqualTo("Mentors.");
            // The lists were left out, so they are empty.
            assertThat(created.volunteerTypes()).isEmpty();
            assertThat(created.expertise()).isEmpty();
            assertThat(created.rolePreferences()).isEmpty();
            assertThat(created.displayName()).isEqualTo("Jane Roe");
            assertThat(created.pictureUrl()).isNull();
            assertThat(created.thumbnailUrl()).isNull();
            assertThat(created.profilePath()).isEqualTo("/volunteer/jane-roe_" + created.id());
            assertThat(volunteerRepository.findById(created.id())).isPresent();
            verify(slackClient).sendNotification(contains(created.profilePath()));
        });
    }

    @Test
    void createRejectsAMissingNameEmailOrStatus() {
        assertThat(post(bodyWith("firstName", null))).hasStatus(400);
        assertThat(post(bodyWith("firstName", "  "))).hasStatus(400);
        assertThat(post(bodyWith("lastName", "  "))).hasStatus(400);
        assertThat(post(bodyWith("email", null))).hasStatus(400);
        assertThat(post(bodyWith("status", null))).hasStatus(400);
        // The keys may also be left out altogether.
        assertThat(post("""
                {"firstName": "Jane", "lastName": "Roe", "status": "ACTIVE"}
                """)).hasStatus(400);
        assertThat(post("""
                {"firstName": "Jane", "lastName": "Roe", "email": "%s@example.org"}
                """.formatted(RandomUtils.generateRandomId()))).hasStatus(400);
    }

    @Test
    void createRejectsAnUnknownStatusOrGender() {
        MvcTestResult retired = post(bodyWith("status", "retired"));
        assertThat(retired).hasStatus(400);
        assertThat(retired).bodyJson().extractingPath("$.error")
                .isEqualTo("'retired' is not a valid value for 'status'. Allowed values: ACTIVE, PAUSED, STOPPED.");
        assertThat(post(bodyWith("gender", "unknown"))).hasStatus(400);
        // Values are the constant names, case and all.
        assertThat(post(bodyWith("status", "active"))).hasStatus(400);
        // Enum indexes are not values either.
        assertThat(post(bodyWith("status", 1))).hasStatus(400);
        assertThat(post(bodyWith("status", "1"))).hasStatus(400);
        assertThat(post(bodyWith("gender", 0))).hasStatus(400);
    }

    @Test
    void createRejectsAnInvalidEmailOrLinkedinUrl() {
        assertThat(post(bodyWith("email", "not-an-email"))).hasStatus(400);
        assertThat(post(bodyWith("linkedinUrl", "linkedin.com/in/jane"))).hasStatus(400);
        assertThat(post(bodyWith("linkedinUrl", "javascript:alert(1)"))).hasStatus(400);
        // An empty string passes @URL, so it is the size limit that turns it away.
        assertThat(post(bodyWith("linkedinUrl", ""))).hasStatus(400);
    }

    @Test
    void createRejectsAnEmailAnotherVolunteerUsesIgnoringCase() {
        // Stored in mixed case, which the API never does, so only a case-insensitive lookup finds it.
        Volunteer existing = volunteer("Jane", "Roe");
        existing.setEmail("Jane." + RandomUtils.generateRandomId() + "@Example.org");
        volunteerRepository.save(existing);

        MvcTestResult result = post(bodyWith("email", existing.getEmail().toLowerCase(Locale.ROOT)));

        assertThat(result).hasStatus(409);
        assertThat(result).bodyJson().extractingPath("$.error")
                .isEqualTo("Email is already in use by another volunteer.");
    }

    // ------------------------------------------------------------------ read

    @Test
    void getReturnsTheVolunteer() {
        Volunteer volunteer = volunteerRepository.save(volunteer("Jane", "Roe"));

        MvcTestResult result = mvc.get().uri(VOLUNTEERS + "/{id}", volunteer.getId()).exchange();

        assertThat(result).hasStatusOk();
        assertThat(result).bodyJson().extractingPath("$.displayName").isEqualTo("Jane Roe");
        assertThat(result).bodyJson().extractingPath("$.status").isEqualTo("ACTIVE");
        assertThat(result).bodyJson().extractingPath("$.profilePath").isEqualTo(volunteer.getProfilePath());
    }

    @Test
    void anUnknownIdIsNotFound() {
        String unknown = RandomUtils.generateRandomId();

        assertThat(mvc.get().uri(VOLUNTEERS + "/{id}", unknown)).hasStatus(404);
        assertThat(patch(unknown, """
                {"status": "PAUSED"}
                """)).hasStatus(404);
        assertThat(delete(unknown)).hasStatus(404);
    }

    // ------------------------------------------------------------------ update

    @Test
    void patchChangesOnlyTheKeysSentAndNullClearsOne() {
        Volunteer volunteer = volunteer("Jane", "Roe");
        volunteer.setGender(Gender.MAN);
        volunteer.setPronouns("They/them");
        volunteer.setRemote(true);
        volunteer.setOrganisation(organisationRepository.save(organisation("Acme")));
        volunteer.setJobRole("Senior Developer");
        volunteer.setPhone("+31612345678");
        volunteer.setGithubHandle("janeroe");
        volunteer.setSlackId("U068AQ9G99F");
        volunteer.setLinkedinUrl("https://linkedin.com/in/jane-roe");
        volunteer.setNotes("Checks assignments.");
        volunteerRepository.save(volunteer);

        MvcTestResult result = patch(volunteer.getId(), """
                {"status": "PAUSED", "organisationId": null, "gender": "WOMAN", "isRemote": null,
                 "notes": "Mentors on Tuesdays."}
                """);

        assertThat(result).hasStatusOk();
        assertThat(result).bodyJson().convertTo(VolunteerResponse.class).satisfies(updated -> {
            // The five keys that were sent.
            assertThat(updated.status()).isEqualTo(VolunteerStatus.PAUSED);
            assertThat(updated.organisation()).isNull();
            assertThat(updated.companyName()).isNull();
            assertThat(updated.gender()).isEqualTo(Gender.WOMAN);
            // A null flag goes back to its default.
            assertThat(updated.isRemote()).isFalse();
            assertThat(updated.notes()).isEqualTo("Mentors on Tuesdays.");
            // Everything else keeps its value.
            assertThat(updated.firstName()).isEqualTo("Jane");
            assertThat(updated.lastName()).isEqualTo("Roe");
            assertThat(updated.pronouns()).isEqualTo("They/them");
            assertThat(updated.jobRole()).isEqualTo("Senior Developer");
            assertThat(updated.email()).isEqualTo(volunteer.getEmail());
            assertThat(updated.phone()).isEqualTo("+31612345678");
            assertThat(updated.githubHandle()).isEqualTo("janeroe");
            assertThat(updated.slackId()).isEqualTo("U068AQ9G99F");
            assertThat(updated.linkedinUrl()).isEqualTo("https://linkedin.com/in/jane-roe");
        });
        verify(slackClient).sendNotification(contains("Volunteer updated"));
        verify(slackClient).sendNotification(contains("| Status | Active | Paused |"));
        verify(slackClient).sendNotification(contains("| Company name | Acme | — |"));
    }

    @Test
    void patchLinksAnotherOrganisationAndPostsTheNames() {
        Volunteer volunteer = volunteer("Jane", "Roe");
        volunteer.setOrganisation(organisationRepository.save(organisation("Acme")));
        volunteerRepository.save(volunteer);
        Organisation initech = organisationRepository.save(organisation("Initech"));

        MvcTestResult result = patch(volunteer.getId(), """
                {"organisationId": "%s"}
                """.formatted(initech.getId()));

        assertThat(result).hasStatusOk();
        assertThat(result).bodyJson().extractingPath("$.organisation.id").isEqualTo(initech.getId());
        assertThat(result).bodyJson().extractingPath("$.companyName").isEqualTo("Initech");
        verify(slackClient).sendNotification(contains("| Company name | Acme | Initech |"));
    }

    @Test
    void aCompanyWithoutALinkKeepsItsTextUntilAnOrganisationIsPicked() {
        Volunteer volunteer = volunteer("Jane", "Roe");
        volunteer.setCompanyName("Acme BV");
        volunteerRepository.save(volunteer);

        MvcTestResult otherField = patch(volunteer.getId(), """
                {"jobRole": "Developer"}
                """);
        assertThat(otherField).hasStatusOk();
        assertThat(otherField).bodyJson().extractingPath("$.organisation").isNull();
        assertThat(otherField).bodyJson().extractingPath("$.companyName").isEqualTo("Acme BV");
        verify(slackClient, never()).sendNotification(contains("Company name"));

        Organisation acme = organisationRepository.save(organisation("Acme"));
        MvcTestResult linked = patch(volunteer.getId(), """
                {"organisationId": "%s"}
                """.formatted(acme.getId()));
        assertThat(linked).hasStatusOk();
        assertThat(linked).bodyJson().extractingPath("$.organisation.id").isEqualTo(acme.getId());
        assertThat(linked).bodyJson().extractingPath("$.companyName").isEqualTo("Acme");
        verify(slackClient).sendNotification(contains("| Company name | Acme BV | Acme |"));

        assertThat(patch(volunteer.getId(), """
                {"organisationId": null}
                """)).bodyJson().extractingPath("$.companyName").isNull();
    }

    @Test
    void aNullOrganisationClearsACompanyWithoutALink() {
        Volunteer volunteer = volunteer("Jane", "Roe");
        volunteer.setCompanyName("Acme BV");
        volunteerRepository.save(volunteer);

        MvcTestResult cleared = patch(volunteer.getId(), """
                {"organisationId": null}
                """);
        assertThat(cleared).hasStatusOk();
        assertThat(cleared).bodyJson().extractingPath("$.companyName").isNull();
        verify(slackClient).sendNotification(contains("| Company name | Acme BV |"));
    }

    @Test
    void linkingTheOrganisationWithTheSameNameSendsNoSlackMessage() {
        Volunteer volunteer = volunteer("Jane", "Roe");
        volunteer.setCompanyName("Acme");
        volunteerRepository.save(volunteer);
        Organisation acme = organisationRepository.save(organisation("Acme"));

        assertThat(patch(volunteer.getId(), """
                {"organisationId": "%s"}
                """.formatted(acme.getId()))).bodyJson().extractingPath("$.organisation.id").isEqualTo(acme.getId());
        verify(slackClient, never()).sendNotification(contains("Volunteer updated"));
    }

    @Test
    void anUnknownOrganisationIsRejected() {
        String unknown = RandomUtils.generateRandomId();
        Volunteer volunteer = volunteerRepository.save(volunteer("Jane", "Roe"));

        MvcTestResult created = post(bodyWith("organisationId", unknown));
        assertThat(created).hasStatus(400);
        assertThat(created).bodyJson().extractingPath("$.error")
                .isEqualTo("The organisation with id '" + unknown + "' does not exist.");
        assertThat(patch(volunteer.getId(), """
                {"organisationId": "%s"}
                """.formatted(unknown))).hasStatus(400);
    }

    @Test
    void aPatchThatChangesNothingPostsNothing() {
        Volunteer volunteer = volunteer("Jane", "Roe");
        volunteer.setVolunteerTypes(EnumSet.of(VolunteerType.TECH));
        volunteerRepository.save(volunteer);

        // The same values again, the list included.
        assertThat(patch(volunteer.getId(), """
                {"status": "ACTIVE", "volunteerTypes": ["TECH"]}
                """)).hasStatusOk();

        verifyNoInteractions(slackClient);
    }

    @Test
    void patchValidatesTheMergedVolunteer() {
        Volunteer volunteer = volunteerRepository.save(volunteer("Jane", "Roe"));

        assertThat(patch(volunteer.getId(), """
                {"firstName": null}
                """)).hasStatus(400);
        assertThat(patch(volunteer.getId(), """
                {"email": null}
                """)).hasStatus(400);
        assertThat(patch(volunteer.getId(), """
                {"status": null}
                """)).hasStatus(400);
        assertThat(patch(volunteer.getId(), """
                {"status": "retired"}
                """)).hasStatus(400);
        assertThat(patch(volunteer.getId(), """
                {"linkedinUrl": "not a url"}
                """)).hasStatus(400);
        assertThat(patch(volunteer.getId(), "{}")).hasStatus(400);
    }

    @Test
    void patchRejectsAnEmailAnotherVolunteerUsesButAcceptsItsOwn() {
        Volunteer first = volunteerRepository.save(volunteer("Jane", "Roe"));
        Volunteer second = volunteerRepository.save(volunteer("John", "Doe"));
        // Read before the PATCH, which writes to this same managed entity.
        String ownEmail = second.getEmail();

        MvcTestResult taken = patch(second.getId(), """
                {"email": "%s"}
                """.formatted(first.getEmail().toUpperCase(Locale.ROOT)));
        assertThat(taken).hasStatus(409);
        assertThat(taken).bodyJson().extractingPath("$.error")
                .isEqualTo("Email is already in use by another volunteer.");

        // Re-sending its own email in capitals is no change, so it must not conflict with itself.
        MvcTestResult own = patch(second.getId(), """
                {"email": "%s"}
                """.formatted(ownEmail.toUpperCase(Locale.ROOT)));
        assertThat(own).hasStatusOk();
        assertThat(own).bodyJson().extractingPath("$.email").isEqualTo(ownEmail);
    }

    // ------------------------------------------------------------------ volunteer types, expertise and role
    // preferences

    @Test
    void createStoresTheListsEachOnceInDeclarationOrder() {
        MvcTestResult result = post("""
                {"firstName": "Jane", "lastName": "Roe", "email": "%s@example.org", "status": "ACTIVE",
                 "volunteerTypes": ["PERSONAL_DEVELOPMENT", "TECH", "TECH"], "expertise": ["HR_MENTOR", "CORE_PROGRAM"],
                 "rolePreferences": ["TEACHING", "ASSIGNMENT_REVIEW", "TEACHING"]}
                """.formatted(RandomUtils.generateRandomId()));

        assertThat(result).hasStatus(201);
        assertThat(result).bodyJson().extractingPath("$.volunteerTypes").asArray()
                .containsExactly("TECH", "PERSONAL_DEVELOPMENT");
        assertThat(result).bodyJson().extractingPath("$.expertise").asArray()
                .containsExactly("CORE_PROGRAM", "HR_MENTOR");
        assertThat(result).bodyJson().extractingPath("$.rolePreferences").asArray()
                .containsExactly("ASSIGNMENT_REVIEW", "TEACHING");
    }

    @Test
    void invalidValuesInTheListsAreRejected() {
        Volunteer volunteer = volunteerRepository.save(volunteer("Jane", "Roe"));

        assertThat(post(bodyWith("volunteerTypes", List.of("catering")))).hasStatus(400);
        assertThat(post(bodyWith("expertise", List.of("catering")))).hasStatus(400);
        assertThat(post(bodyWith("rolePreferences", List.of("catering")))).hasStatus(400);
        // A bare value instead of an array.
        assertThat(post(bodyWith("volunteerTypes", "TECH"))).hasStatus(400);
        assertThat(patch(volunteer.getId(), """
                {"volunteerTypes": [null]}
                """)).hasStatus(400);
        assertThat(patch(volunteer.getId(), """
                {"expertise": "CORE_PROGRAM"}
                """)).hasStatus(400);
        assertThat(patch(volunteer.getId(), """
                {"rolePreferences": ["catering"]}
                """)).hasStatus(400);
    }

    @Test
    void patchReplacesTheListsAndNullOrAnEmptyListClearsThem() {
        Volunteer volunteer = volunteer("Jane", "Roe");
        volunteer.setVolunteerTypes(EnumSet.of(VolunteerType.TECH));
        volunteer.setExpertise(EnumSet.of(VolunteerExpertise.CORE_PROGRAM));
        volunteer.setRolePreferences(EnumSet.of(VolunteerAssignmentType.TEACHING));
        volunteerRepository.save(volunteer);

        MvcTestResult replaced = patch(volunteer.getId(), """
                {"volunteerTypes": ["PERSONAL_DEVELOPMENT"], "rolePreferences": ["HR_MENTORSHIP", "TEACHING"]}
                """);

        assertThat(replaced).hasStatusOk();
        assertThat(replaced).bodyJson().extractingPath("$.volunteerTypes").asArray()
                .containsExactly("PERSONAL_DEVELOPMENT");
        // Left out, so kept.
        assertThat(replaced).bodyJson().extractingPath("$.expertise").asArray().containsExactly("CORE_PROGRAM");
        assertThat(replaced).bodyJson().extractingPath("$.rolePreferences").asArray()
                .containsExactly("TEACHING", "HR_MENTORSHIP");
        verify(slackClient).sendNotification(contains("| Volunteer types | Tech | Personal development |"));
        verify(slackClient).sendNotification(contains("| Role preferences | Teaching | Hr mentorship, Teaching |"));

        MvcTestResult cleared = patch(volunteer.getId(), """
                {"volunteerTypes": [], "expertise": null, "rolePreferences": null}
                """);

        assertThat(cleared).hasStatusOk();
        assertThat(cleared).bodyJson().extractingPath("$.volunteerTypes").asArray().isEmpty();
        assertThat(cleared).bodyJson().extractingPath("$.expertise").asArray().isEmpty();
        assertThat(cleared).bodyJson().extractingPath("$.rolePreferences").asArray().isEmpty();
        verify(slackClient).sendNotification(contains("| Volunteer types | Personal development | — |"));
        verify(slackClient).sendNotification(contains("| Expertise | Core program | — |"));
    }

    // ------------------------------------------------------------------ delete

    @Test
    void deleteRemovesTheVolunteerAndItsPicture() {
        Volunteer volunteer = volunteerRepository.save(volunteer("Jane", "Roe"));

        assertThat(delete(volunteer.getId())).hasStatus(204);

        assertThat(volunteerRepository.existsById(volunteer.getId())).isFalse();
        verify(fileStorageService).deleteAllWithPrefix("images/volunteers/" + volunteer.getId() + "/");
        verify(slackClient).sendNotification(contains("Volunteer deleted"));
    }

    // ------------------------------------------------------------------ list

    @Test
    void theListIsOrderedByFirstNameThenLastNameIgnoringCaseInEitherDirection() {
        // The shared random prefix keeps local volunteers from sorting between these.
        String prefix = RandomUtils.generateRandomId();
        Volunteer bravo = volunteerRepository.save(volunteer(prefix + " Bravo", "Roe"));
        Volunteer charlie = volunteerRepository.save(volunteer(prefix + " charlie", "Roe"));
        Volunteer alphaZwart = volunteerRepository.save(volunteer(prefix + " alpha", "Zwart"));
        Volunteer alphaDeJong = volunteerRepository.save(volunteer(prefix + " alpha", "de Jong"));

        // The last name breaks ties and stays ascending in both directions.
        assertThat(ids(everySummary("ASC"))).containsSubsequence(alphaDeJong.getId(), alphaZwart.getId(),
                bravo.getId(), charlie.getId());
        assertThat(ids(everySummary("DESC"))).containsSubsequence(charlie.getId(), bravo.getId(),
                alphaDeJong.getId(), alphaZwart.getId());
    }

    @Test
    void theListCarriesTheSummaryFields() {
        Volunteer volunteer = volunteer("Jane", "Roe");
        volunteer.setPictureId("IMGface00001");
        Organisation acme = organisationRepository.save(organisation("Acme"));
        volunteer.setOrganisation(acme);
        volunteer.setJobRole("Recruiter");
        volunteer.setGithubHandle("janeroe");
        volunteer.setSlackId("U068AQ9G99F");
        volunteer.setLinkedinUrl("https://linkedin.com/in/jane-roe");
        volunteer.setVolunteerTypes(EnumSet.of(VolunteerType.TECH));
        volunteer.setExpertise(EnumSet.of(VolunteerExpertise.CORE_PROGRAM, VolunteerExpertise.HR_MENTOR));
        volunteer.setRolePreferences(EnumSet.of(VolunteerAssignmentType.TEACHING));
        volunteer.setNotes("Hires interns.");
        volunteerRepository.save(volunteer);

        Map<String, Object> summary = everySummary("ASC").stream()
                .filter(candidate -> volunteer.getId().equals(candidate.get("id")))
                .findFirst()
                .orElseThrow();

        assertThat(summary)
                .containsEntry("displayName", "Jane Roe")
                .containsEntry("profilePath", volunteer.getProfilePath())
                .containsEntry("thumbnailUrl", volunteer.getThumbnailUrl())
                .containsEntry("status", "ACTIVE")
                .containsEntry("companyName", "Acme")
                .hasEntrySatisfying("organisation", organisation -> assertThat(organisation)
                        .asInstanceOf(InstanceOfAssertFactories.map(String.class, Object.class))
                        .containsEntry("id", acme.getId()))
                .containsEntry("jobRole", "Recruiter")
                .containsEntry("email", volunteer.getEmail())
                .containsEntry("githubHandle", "janeroe")
                .containsEntry("slackId", "U068AQ9G99F")
                .containsEntry("linkedinUrl", "https://linkedin.com/in/jane-roe")
                .containsEntry("volunteerTypes", List.of("TECH"))
                .containsEntry("expertise", List.of("CORE_PROGRAM", "HR_MENTOR"))
                .containsEntry("rolePreferences", List.of("TEACHING"))
                .doesNotContainKeys("notes", "pictureUrl");
    }

    @Test
    void pagingParametersOutOfBoundsAreRejected() {
        assertThat(list("?size=5001")).hasStatus(400);
        assertThat(list("?size=0")).hasStatus(400);
        assertThat(list("?page=-1")).hasStatus(400);
        assertThat(list("?direction=sideways")).hasStatus(400);
    }

    // ------------------------------------------------------------------ helpers

    private MvcTestResult post(String body) {
        return mvc.post().uri(VOLUNTEERS).header(AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(body).exchange();
    }

    private MvcTestResult patch(String id, String body) {
        return mvc.patch().uri(VOLUNTEERS + "/{id}", id).header(AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(body).exchange();
    }

    private MvcTestResult delete(String id) {
        return mvc.delete().uri(VOLUNTEERS + "/{id}", id).header(AUTHORIZATION, "Bearer " + token).exchange();
    }

    private MvcTestResult list(String query) {
        return mvc.get().uri(VOLUNTEERS + query).exchange();
    }

    // A valid create body with one member replaced, so a 400 can only come from that member.
    private String bodyWith(String key, Object value) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("firstName", "Jane");
        body.put("lastName", "Roe");
        body.put("email", RandomUtils.generateRandomId() + "@example.org");
        body.put("status", "ACTIVE");
        body.put(key, value);
        return objectMapper.writeValueAsString(body);
    }

    // The whole list, page by page, because local volunteers share the table with the seeded ones.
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

    private static Organisation organisation(String name) {
        return Organisation.builder()
                .id(RandomUtils.generateRandomId())
                .name(name)
                .status(OrganisationStatus.ACTIVE)
                .build();
    }

    // The email is lower case, as the API always stores it.
    private static Volunteer volunteer(String firstName, String lastName) {
        return Volunteer.builder()
                .id(RandomUtils.generateRandomId())
                .firstName(firstName)
                .lastName(lastName)
                .email((RandomUtils.generateRandomId() + "@example.org").toLowerCase(Locale.ROOT))
                .status(VolunteerStatus.ACTIVE)
                .build();
    }
}

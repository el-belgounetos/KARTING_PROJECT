package fr.eb.tournament.config;

import fr.eb.tournament.repository.ProcessedRequestRepository;
import fr.eb.tournament.service.PlayerService;
import fr.eb.tournament.support.TestFixtures;
import jakarta.servlet.Filter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The whole chain: password filter, controllers, error messages and database.
 */
@SpringBootTest
class SecurityIntegrationTest {

    private static final String EMAIL = "mario@kart.test";

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private PlayerService playerService;
    @Autowired
    private ProcessedRequestRepository processedRequestRepository;
    @Value("${admin.password}")
    private String password;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .addFilters(context.getBean("springSecurityFilterChain", Filter.class))
                .build();
        processedRequestRepository.deleteAll();
        playerService.deleteAllPlayers();
        playerService.createPlayer(TestFixtures.playerDto(null, "Mario", null, null));
    }

    @ParameterizedTest
    @CsvSource({
            "DELETE, /api/players",
            "DELETE, /api/admin/players",
            "POST, /api/admin/generate-players/5",
            "POST, /api/ranks",
            "POST, /api/results",
            "POST, /api/history",
            "DELETE, /api/history/1",
            "POST, /api/counters",
            "POST, /api/admin/discovery/beacon",
            "POST, /api/admin/discovery/consoles/snes-1/commit-results",
            "GET, /api/admin/discovery/consoles",
            "GET, /api/admin/stats",
            "GET, /api/players",
            "GET, /api/teams/1/players"
    })
    void withoutPasswordEveryWriteAndEveryPersonalDetailIsRefused(String method, String path) throws Exception {
        mockMvc.perform(request(HttpMethod.valueOf(method), path)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized())
                // With this header the browser would open its own window and keep the password
                .andExpect(header().doesNotExist(HttpHeaders.WWW_AUTHENTICATE))
                .andExpect(jsonPath("$.message").value("Mot de passe d'administration demandé."));

        assertThat(playerService.getAllPlayers()).hasSize(1);
    }

    @Test
    void aWrongPasswordIsRefusedWithItsOwnMessage() throws Exception {
        mockMvc.perform(get("/api/players").header(HttpHeaders.AUTHORIZATION, basic("mauvais-mot-de-passe")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Mot de passe d'administration incorrect."));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/api/ranks", "/api/disciplines", "/v3/api-docs"})
    void publicPagesNeedNoPasswordAndHoldNoPersonalDetail(String path) throws Exception {
        String body = mockMvc.perform(get(path))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        assertThat(body).doesNotContain(EMAIL).doesNotContain("\"age\":" + TestFixtures.DEFAULT_AGE);
    }

    @Test
    void theOrganiserReadsThePlayers() throws Exception {
        mockMvc.perform(get("/api/players").header(HttpHeaders.AUTHORIZATION, basic(password)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].email").value(EMAIL));
    }

    @Test
    void aMissingImageIsNotFoundAndNotAnUnexpectedError() throws Exception {
        mockMvc.perform(get("/images/players/absent.png")).andExpect(status().isNotFound());
    }

    @Test
    void theOldDevelopmentAddressMayStillCallTheApi() throws Exception {
        mockMvc.perform(options("/api/results")
                        .header(HttpHeaders.ORIGIN, "http://localhost:4200")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "authorization"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:4200"));
    }

    @Test
    void aResultIsCreatedThenRecognised() throws Exception {
        Long playerId = playerService.getAllPlayers().getFirst().getId();
        String body = """
                {"requestId":"envoi-1","playerId":%d,"points":15,"victory":true,"consoleName":"SNES","cupName":"Mushroom"}
                """.formatted(playerId);

        postAsAdmin("/api/results", body).andExpect(status().isCreated())
                .andExpect(jsonPath("$.alreadyRecorded").value(false));
        postAsAdmin("/api/results", body).andExpect(status().isOk())
                .andExpect(jsonPath("$.alreadyRecorded").value(true));

        mockMvc.perform(get("/api/ranks"))
                .andExpect(jsonPath("$[0].points").value(15))
                .andExpect(jsonPath("$[0].totalGames").value(1));
    }

    @Test
    void anIncompleteResultSaysWhatIsMissing() throws Exception {
        postAsAdmin("/api/results", "{\"requestId\":\"envoi-1\",\"points\":15}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.playerId").value("Le joueur est obligatoire"))
                .andExpect(jsonPath("$.errors.consoleName").value("La console est obligatoire"));
    }

    @Test
    void aDuplicatePseudoAndAMissingAgeAreReported() throws Exception {
        postAsAdmin("/api/players",
                "{\"name\":\"Mario\",\"firstname\":\"Bros\",\"pseudo\":\"mario\",\"age\":30,\"email\":\"a@b.fr\"}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(containsString("déjà pris")));
        postAsAdmin("/api/players",
                "{\"name\":\"Luigi\",\"firstname\":\"Bros\",\"pseudo\":\"Luigi\",\"email\":\"a@b.fr\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.age").value("L'âge est obligatoire"));
    }

    @Test
    void theHttpBeaconRegistersOneStationWhateverTheCaseOfItsNames() throws Exception {
        String snakeCase = """
                {"station_id":"balise-test","host":"192.168.1.50","port":8080,"console_id":"snes",
                 "console_name":"SNES","game_title":"SMK","connected":true,"discipline":"RACING","timestamp":1.5}
                """;
        postAsAdmin("/api/admin/discovery/beacon", snakeCase).andExpect(status().isAccepted());
        postAsAdmin("/api/admin/discovery/consoles/balise-test/approve", "{}").andExpect(status().isOk());
        postAsAdmin("/api/admin/discovery/beacon", "{\"stationId\":\"balise-test\",\"gameTitle\":\"SMK 2\"}")
                .andExpect(status().isAccepted());
        postAsAdmin("/api/admin/discovery/beacon", "{\"host\":\"192.168.1.51\"}")
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/admin/discovery/consoles").header(HttpHeaders.AUTHORIZATION, basic(password)))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].status").value("APPROVED"))
                .andExpect(jsonPath("$[0].ipAddress").value("192.168.1.50"))
                .andExpect(jsonPath("$[0].detectedGameTitle").value("SMK 2"));
    }

    private org.springframework.test.web.servlet.ResultActions postAsAdmin(String path, String body) throws Exception {
        return mockMvc.perform(post(path)
                .header(HttpHeaders.AUTHORIZATION, basic(password))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private static String basic(String password) {
        String account = SecurityConfig.ADMIN_USERNAME + ":" + password;
        return "Basic " + Base64.getEncoder().encodeToString(account.getBytes(StandardCharsets.UTF_8));
    }
}

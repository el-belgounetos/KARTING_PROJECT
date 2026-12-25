package fr.eb.tournament.controller;

import fr.eb.tournament.config.MirrorProperties;
import fr.eb.tournament.discovery.ConsoleApprovalRequestDTO;
import fr.eb.tournament.discovery.ConsoleDiscoveryController;
import fr.eb.tournament.discovery.ConsoleDiscoveryService;
import fr.eb.tournament.discovery.DiscoveredConsoleDTO;
import fr.eb.tournament.discovery.GameCupService;
import fr.eb.tournament.discovery.ManualStationCreationDTO;
import fr.eb.tournament.discovery.MatchResultValidationDTO;
import fr.eb.tournament.dto.MirrorStatusDTO;
import fr.eb.tournament.dto.PlayerStatsDTO;
import fr.eb.tournament.dto.TeamStatsDTO;
import fr.eb.tournament.service.MirrorSyncService;
import fr.eb.tournament.service.PlayerService;
import fr.eb.tournament.service.QRCodeService;
import fr.eb.tournament.service.TeamService;
import fr.eb.tournament.service.TournamentConfigService;
import fr.eb.tournament.support.TestFixtures;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.NoSuchElementException;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class AdminAndDiscoveryControllersTest {

    private static final int QR_SIZE = 200;
    private static final int GENERATED_PLAYERS = 5;
    private static final int GENERATED_TEAMS = 4;
    private static final long TOTAL_PLAYERS = 10L;
    private static final long PLAYERS_WITH_AVATAR = 6L;
    private static final long PLAYERS_WITHOUT_AVATAR = 4L;
    private static final long TOTAL_TEAMS = 3L;
    private static final long TEAMS_WITH_LOGO = 2L;
    private static final long TEAMS_WITHOUT_LOGO = 1L;
    private static final byte[] SAMPLE_QR_BYTES = {1, 2, 3};

    @Mock
    private PlayerService playerService;
    @Mock
    private TeamService teamService;
    @Mock
    private TournamentConfigService tournamentConfigService;
    @Mock
    private QRCodeService qrCodeService;
    @Mock
    private MirrorProperties mirrorProperties;
    @Mock
    private MirrorSyncService mirrorSyncService;
    @Mock
    private ConsoleDiscoveryService discoveryService;
    @Mock
    private GameCupService gameCupService;

    private MockMvc adminMockMvc;
    private MockMvc discoveryMockMvc;

    @BeforeEach
    void setUp() {
        AdminController adminController = new AdminController(
                playerService,
                teamService,
                tournamentConfigService,
                qrCodeService,
                mirrorProperties,
                mirrorSyncService);
        ReflectionTestUtils.setField(adminController, "frontendUrl", "http://localhost:4200");
        ReflectionTestUtils.setField(adminController, "qrCodeWidth", QR_SIZE);
        ReflectionTestUtils.setField(adminController, "qrCodeHeight", QR_SIZE);

        adminMockMvc = MockMvcBuilders.standaloneSetup(adminController).build();
        discoveryMockMvc = MockMvcBuilders.standaloneSetup(
                new ConsoleDiscoveryController(discoveryService, gameCupService)).build();
    }

    @Test
    void adminPlayerAndTeamEndpoints_delegateToServices() throws Exception {
        when(playerService.getPlayerStats())
                .thenReturn(new PlayerStatsDTO(TOTAL_PLAYERS, PLAYERS_WITH_AVATAR, PLAYERS_WITHOUT_AVATAR));
        when(teamService.getTeamStats())
                .thenReturn(new TeamStatsDTO(TOTAL_TEAMS, TEAMS_WITH_LOGO, TEAMS_WITHOUT_LOGO));

        adminMockMvc.perform(post("/api/admin/generate-players/" + GENERATED_PLAYERS + "?assignImage=false"))
                .andExpect(status().isOk());
        verify(playerService).generatePlayers(GENERATED_PLAYERS, false);

        adminMockMvc.perform(delete("/api/admin/players")).andExpect(status().isOk());
        verify(playerService).deleteAllPlayers();

        adminMockMvc.perform(get("/api/admin/stats"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalPlayers").value(TOTAL_PLAYERS));

        adminMockMvc.perform(post("/api/admin/generate-teams/" + GENERATED_TEAMS + "?assignLogo=true"))
                .andExpect(status().isOk());
        verify(teamService).generateTeams(GENERATED_TEAMS, true);

        adminMockMvc.perform(delete("/api/admin/teams")).andExpect(status().isOk());
        verify(teamService).deleteAllTeams();

        adminMockMvc.perform(get("/api/admin/team-stats"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalTeams").value(TOTAL_TEAMS));
    }

    @Test
    void adminConfigAndMirrorEndpoints_returnAndUpdateState() throws Exception {
        when(tournamentConfigService.getConfig()).thenReturn(TestFixtures.configDto(true, true));
        when(tournamentConfigService.updateConfig(any())).thenReturn(TestFixtures.configDto(false, true));
        when(mirrorSyncService.getStatus()).thenReturn(MirrorStatusDTO.builder().enabled(false).build());
        when(mirrorSyncService.syncNow()).thenReturn(MirrorStatusDTO.builder().enabled(true).build());

        adminMockMvc.perform(get("/api/admin/tournament-config"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.allowPlayerImageReuse").value(true));

        adminMockMvc.perform(put("/api/admin/tournament-config")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"allowPlayerImageReuse\":false,\"allowTeamLogoReuse\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.allowPlayerImageReuse").value(false));

        adminMockMvc.perform(get("/api/admin/mirror/status")).andExpect(status().isOk());
        adminMockMvc.perform(post("/api/admin/mirror/sync")).andExpect(status().isOk());
    }

    @Test
    void adminQrCodeEndpoint_handlesLocalRemoteAndErrors() throws Exception {
        when(qrCodeService.generateQRCode(anyString(), eq(QR_SIZE), eq(QR_SIZE))).thenReturn(SAMPLE_QR_BYTES);
        when(mirrorProperties.isRemoteQrAvailable()).thenReturn(false);

        adminMockMvc.perform(get("/api/admin/qrcode"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_PNG));

        adminMockMvc.perform(get("/api/admin/qrcode?mode=remote"))
                .andExpect(status().isBadRequest());

        when(mirrorProperties.isRemoteQrAvailable()).thenReturn(true);
        when(mirrorProperties.getPublicUrl()).thenReturn("https://rank.example.com");
        adminMockMvc.perform(get("/api/admin/qrcode?mode=remote"))
                .andExpect(status().isOk());

        when(qrCodeService.generateQRCode(anyString(), anyInt(), anyInt())).thenThrow(new RuntimeException("fail"));
        adminMockMvc.perform(get("/api/admin/qrcode"))
                .andExpect(status().isInternalServerError());
    }

    @Test
    void discoveryCreateManualStation_acceptsPayloadWithoutNumSlots() throws Exception {
        DiscoveredConsoleDTO console = DiscoveredConsoleDTO.builder().stationId("snes-1").status("MANUAL").build();
        when(discoveryService.createManualStation(any(ManualStationCreationDTO.class))).thenReturn(console);

        postJson(discoveryMockMvc, "/api/admin/discovery/consoles/manual", "{\"stationName\":\"Borne 1\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stationId").value("snes-1"));
    }

    @Test
    void discoveryLifecycleEndpoints_handleFoundAndMissingConsoles() throws Exception {
        DiscoveredConsoleDTO console = DiscoveredConsoleDTO.builder().stationId("snes-1").status("MANUAL").build();
        when(discoveryService.getAllDiscoveredConsoles()).thenReturn(List.of(console));
        when(discoveryService.approveConsole(eq("snes-1"), any(ConsoleApprovalRequestDTO.class))).thenReturn(console);
        when(discoveryService.approveConsole(eq("missing"), any())).thenThrow(new NoSuchElementException("missing"));
        when(discoveryService.rejectConsole("snes-1")).thenReturn(console);
        when(discoveryService.rejectConsole("missing")).thenThrow(new NoSuchElementException("missing"));
        when(discoveryService.disconnectConsole("snes-1")).thenReturn(console);
        when(discoveryService.disconnectConsole("missing")).thenThrow(new NoSuchElementException("missing"));

        discoveryMockMvc.perform(get("/api/admin/discovery/consoles"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].stationId").value("snes-1"));

        postJson(discoveryMockMvc, "/api/admin/discovery/consoles/snes-1/approve", "{\"stationName\":\"Borne 1\"}")
                .andExpect(status().isOk());
        postJson(discoveryMockMvc, "/api/admin/discovery/consoles/missing/approve", "{}")
                .andExpect(status().isNotFound());

        discoveryMockMvc.perform(post("/api/admin/discovery/consoles/snes-1/reject")).andExpect(status().isOk());
        discoveryMockMvc.perform(post("/api/admin/discovery/consoles/missing/reject")).andExpect(status().isNotFound());

        discoveryMockMvc.perform(post("/api/admin/discovery/consoles/snes-1/disconnect")).andExpect(status().isOk());
        discoveryMockMvc.perform(post("/api/admin/discovery/consoles/missing/disconnect")).andExpect(status().isNotFound());
    }

    @Test
    void discoverySessionResultsEndpoints_stageAdjustAndCommit() throws Exception {
        DiscoveredConsoleDTO console = DiscoveredConsoleDTO.builder().stationId("snes-1").build();
        when(discoveryService.getStagedResults("snes-1"))
                .thenReturn(MatchResultValidationDTO.builder().stationId("snes-1").build());
        when(discoveryService.getStagedResults("missing")).thenThrow(new NoSuchElementException("missing"));
        when(discoveryService.commitMatchResults(any())).thenReturn(console);

        discoveryMockMvc.perform(get("/api/admin/discovery/consoles/snes-1/session-results"))
                .andExpect(status().isOk());
        discoveryMockMvc.perform(get("/api/admin/discovery/consoles/missing/session-results"))
                .andExpect(status().isNotFound());

        postJson(discoveryMockMvc, "/api/admin/discovery/consoles/snes-1/adjust-results", "{\"stationId\":\"snes-1\"}")
                .andExpect(status().isOk());
        postJson(discoveryMockMvc, "/api/admin/discovery/consoles/snes-1/commit-results", "{\"gameTitle\":\"SMK\"}")
                .andExpect(status().isOk());
    }

    private ResultActions postJson(MockMvc mockMvc, String url, String jsonBody) throws Exception {
        return mockMvc.perform(post(url)
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonBody));
    }
}

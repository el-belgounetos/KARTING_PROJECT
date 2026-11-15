package fr.eb.tournament.controller;

import fr.eb.tournament.config.MirrorProperties;
import fr.eb.tournament.discovery.ConsoleApprovalRequestDTO;
import fr.eb.tournament.discovery.ConsoleDiscoveryController;
import fr.eb.tournament.discovery.ConsoleDiscoveryService;
import fr.eb.tournament.discovery.DiscoveredConsoleDTO;
import fr.eb.tournament.discovery.ManualStationCreationDTO;
import fr.eb.tournament.discovery.MatchResultValidationDTO;
import fr.eb.tournament.dto.MirrorStatusDTO;
import fr.eb.tournament.dto.PlayerStatsDTO;
import fr.eb.tournament.dto.TeamStatsDTO;
import fr.eb.tournament.dto.TournamentConfigDTO;
import fr.eb.tournament.service.MirrorSyncService;
import fr.eb.tournament.service.PlayerService;
import fr.eb.tournament.service.QRCodeService;
import fr.eb.tournament.service.TeamService;
import fr.eb.tournament.service.TournamentConfigService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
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

    @Test
    void adminController_endpointsDelegateAndReturnExpectedResponses() throws Exception {
        AdminController controller = new AdminController(
                playerService,
                teamService,
                tournamentConfigService,
                qrCodeService,
                mirrorProperties,
                mirrorSyncService);
        ReflectionTestUtils.setField(controller, "frontendUrl", "http://localhost:4200");
        ReflectionTestUtils.setField(controller, "qrCodeWidth", QR_SIZE);
        ReflectionTestUtils.setField(controller, "qrCodeHeight", QR_SIZE);

        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(controller).build();

        when(playerService.getPlayerStats()).thenReturn(new PlayerStatsDTO(10, 6, 4));
        when(teamService.getTeamStats()).thenReturn(new TeamStatsDTO(3, 2, 1));
        when(tournamentConfigService.getConfig()).thenReturn(new TournamentConfigDTO(1L, true, true));
        when(tournamentConfigService.updateConfig(any())).thenReturn(new TournamentConfigDTO(1L, false, true));
        when(mirrorSyncService.getStatus()).thenReturn(MirrorStatusDTO.builder().enabled(false).build());
        when(mirrorSyncService.syncNow()).thenReturn(MirrorStatusDTO.builder().enabled(true).build());
        when(qrCodeService.generateQRCode(anyString(), eq(QR_SIZE), eq(QR_SIZE))).thenReturn(new byte[]{1, 2, 3});
        when(mirrorProperties.isRemoteQrAvailable()).thenReturn(false);

        mockMvc.perform(post("/api/admin/generate-players/5?assignImage=false"))
                .andExpect(status().isOk());
        verify(playerService).generatePlayers(5, false);

        mockMvc.perform(delete("/api/admin/players")).andExpect(status().isOk());
        verify(playerService).deleteAllPlayers();

        mockMvc.perform(get("/api/admin/stats"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalPlayers").value(10));

        mockMvc.perform(post("/api/admin/generate-teams/4?assignLogo=true"))
                .andExpect(status().isOk());
        verify(teamService).generateTeams(4, true);

        mockMvc.perform(delete("/api/admin/teams")).andExpect(status().isOk());
        verify(teamService).deleteAllTeams();

        mockMvc.perform(get("/api/admin/team-stats"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalTeams").value(3));

        mockMvc.perform(get("/api/admin/tournament-config"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.allowPlayerImageReuse").value(true));

        mockMvc.perform(put("/api/admin/tournament-config")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"allowPlayerImageReuse\":false,\"allowTeamLogoReuse\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.allowPlayerImageReuse").value(false));

        mockMvc.perform(get("/api/admin/mirror/status")).andExpect(status().isOk());
        mockMvc.perform(post("/api/admin/mirror/sync")).andExpect(status().isOk());

        mockMvc.perform(get("/api/admin/qrcode"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_PNG));

        mockMvc.perform(get("/api/admin/qrcode?mode=remote"))
                .andExpect(status().isBadRequest());

        when(mirrorProperties.isRemoteQrAvailable()).thenReturn(true);
        when(mirrorProperties.getPublicUrl()).thenReturn("https://rank.example.com");
        mockMvc.perform(get("/api/admin/qrcode?mode=remote"))
                .andExpect(status().isOk());

        when(qrCodeService.generateQRCode(anyString(), anyInt(), anyInt())).thenThrow(new RuntimeException("fail"));
        mockMvc.perform(get("/api/admin/qrcode"))
                .andExpect(status().isInternalServerError());
    }

    @Test
    void consoleDiscoveryController_endpointsHandleSuccessAndNotFound() throws Exception {
        ConsoleDiscoveryController controller = new ConsoleDiscoveryController(discoveryService);
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(controller).build();

        DiscoveredConsoleDTO console = DiscoveredConsoleDTO.builder().stationId("snes-1").status("MANUAL").build();
        when(discoveryService.getAllDiscoveredConsoles()).thenReturn(List.of(console));
        when(discoveryService.createManualStation(any(ManualStationCreationDTO.class))).thenReturn(console);
        when(discoveryService.approveConsole(eq("snes-1"), any(ConsoleApprovalRequestDTO.class))).thenReturn(console);
        when(discoveryService.approveConsole(eq("missing"), any())).thenThrow(new NoSuchElementException("missing"));
        when(discoveryService.getStagedResults("snes-1")).thenReturn(MatchResultValidationDTO.builder().stationId("snes-1").build());
        when(discoveryService.getStagedResults("missing")).thenThrow(new NoSuchElementException("missing"));
        when(discoveryService.commitMatchResults(any())).thenReturn(console);
        when(discoveryService.rejectConsole("snes-1")).thenReturn(console);
        when(discoveryService.rejectConsole("missing")).thenThrow(new NoSuchElementException("missing"));
        when(discoveryService.disconnectConsole("snes-1")).thenReturn(console);
        when(discoveryService.disconnectConsole("missing")).thenThrow(new NoSuchElementException("missing"));

        mockMvc.perform(get("/api/admin/discovery/consoles"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].stationId").value("snes-1"));

        mockMvc.perform(post("/api/admin/discovery/consoles/manual")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"stationName\":\"Borne 1\",\"numSlots\":4}"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/admin/discovery/consoles/snes-1/approve")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"stationName\":\"Borne 1\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/admin/discovery/consoles/missing/approve")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/admin/discovery/consoles/snes-1/session-results"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/admin/discovery/consoles/missing/session-results"))
                .andExpect(status().isNotFound());

        mockMvc.perform(post("/api/admin/discovery/consoles/snes-1/adjust-results")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"stationId\":\"snes-1\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/admin/discovery/consoles/snes-1/commit-results")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"gameTitle\":\"SMK\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/admin/discovery/consoles/snes-1/reject")).andExpect(status().isOk());
        mockMvc.perform(post("/api/admin/discovery/consoles/missing/reject")).andExpect(status().isNotFound());

        mockMvc.perform(post("/api/admin/discovery/consoles/snes-1/disconnect")).andExpect(status().isOk());
        mockMvc.perform(post("/api/admin/discovery/consoles/missing/disconnect")).andExpect(status().isNotFound());
    }
}

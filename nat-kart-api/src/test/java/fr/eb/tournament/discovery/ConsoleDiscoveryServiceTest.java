package fr.eb.tournament.discovery;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class ConsoleDiscoveryServiceTest {

    @Mock
    private MatchValidationService matchValidationService;

    private ConsoleDiscoveryService discoveryService;

    @BeforeEach
    void setUp() {
        discoveryService = new ConsoleDiscoveryService(matchValidationService);
    }

    @Test
    void manualStationLifecycleApproveRejectDisconnect() {
        ManualStationCreationDTO request = new ManualStationCreationDTO();
        request.setStationName("Borne SNES 1");
        request.setConsoleType("SNES");
        request.setDiscipline("RACING");
        request.setPlayerSlots(Map.of("J1", "Alice"));

        DiscoveredConsoleDTO created = discoveryService.createManualStation(request);
        assertNotNull(created.getStationId());
        assertEquals(ConsoleDiscoveryService.STATUS_MANUAL, created.getStatus());

        ConsoleApprovalRequestDTO approval = new ConsoleApprovalRequestDTO();
        approval.setStationName("Borne SNES Validée");
        approval.setConfirmedConsoleType("SNES");
        approval.setConfirmedDiscipline("RACING");
        DiscoveredConsoleDTO approved = discoveryService.approveConsole(created.getStationId(), approval);
        assertEquals(ConsoleDiscoveryService.STATUS_APPROVED, approved.getStatus());

        DiscoveredConsoleDTO disconnected = discoveryService.disconnectConsole(created.getStationId());
        assertEquals(ConsoleDiscoveryService.STATUS_DISCONNECTED, disconnected.getStatus());

        DiscoveredConsoleDTO rejected = discoveryService.rejectConsole(created.getStationId());
        assertEquals(ConsoleDiscoveryService.STATUS_REJECTED, rejected.getStatus());

        verify(matchValidationService).buildDefaultSlotResults(
                eq(MatchValidationService.DEFAULT_SLOTS_COUNT),
                eq(Map.of("J1", "Alice")),
                eq(Map.of()));
        verify(matchValidationService).stageResults(eq(created.getStationId()), any(MatchResultValidationDTO.class));
    }

    @Test
    void beaconPayload_manualRegistration_and_stagedResults() {
        discoveryService.processBeaconPayload(
                "{\"station_id\":\"snes-1\",\"port\":9090,\"host\":\"192.168.1.50\",\"console_name\":\"SNES\",\"game_title\":\"SMK\",\"discipline\":\"RACING\"}",
                "127.0.0.1");
        discoveryService.processBeaconPayload(
                "{\"station_id\":\"snes-1\",\"console_name\":\"SNES\",\"game_title\":\"SMK 2\"}",
                "127.0.0.1");
        discoveryService.processBeaconPayload("not-json", "127.0.0.1");

        assertEquals(1, discoveryService.getAllDiscoveredConsoles().size());
        DiscoveredConsoleDTO found = discoveryService.getConsoleById("snes-1").orElseThrow();
        assertEquals("SMK 2", found.getDetectedGameTitle());

        discoveryService.getStagedResults("snes-1");
        verify(matchValidationService).getOrCreateStagedResults(
                eq("snes-1"), eq("SMK 2"), eq(MatchValidationService.DEFAULT_SLOTS_COUNT), any(), any());

        MatchResultValidationDTO validation = MatchResultValidationDTO.builder()
                .stationId("snes-1")
                .build();
        discoveryService.updateStagedResults("snes-1", validation);
        verify(matchValidationService).stageResults("snes-1", validation);

        DiscoveredConsoleDTO committed = discoveryService.commitMatchResults(validation);
        assertEquals("snes-1", committed.getStationId());
        verify(matchValidationService).commitMatchResults(validation);

        DiscoveredConsoleDTO manualDto = DiscoveredConsoleDTO.builder().stationName("Manual").build();
        discoveryService.registerManual(manualDto);
        assertNotNull(manualDto.getStationId());
        assertEquals(ConsoleDiscoveryService.STATUS_DISCOVERED, manualDto.getStatus());

        discoveryService.stopListener();
    }
}

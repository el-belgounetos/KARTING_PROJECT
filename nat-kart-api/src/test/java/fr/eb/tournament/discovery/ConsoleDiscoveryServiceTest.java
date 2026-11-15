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
                eq(4),
                eq(Map.of("J1", "Alice")),
                eq(Map.of()));
        verify(matchValidationService).stageResults(eq(created.getStationId()), any(MatchResultValidationDTO.class));
    }
}

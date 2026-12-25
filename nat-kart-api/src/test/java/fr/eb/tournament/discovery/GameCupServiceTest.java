package fr.eb.tournament.discovery;

import com.sun.net.httpserver.HttpServer;
import fr.eb.tournament.exception.ConflictException;
import fr.eb.tournament.exception.ResourceNotFoundException;
import fr.eb.tournament.exception.StationUnavailableException;
import fr.eb.tournament.service.ResultService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GameCupServiceTest {

    private static final String STATION = "gmk-station-salle";
    private static final String LOOPBACK = "127.0.0.1";
    private static final String CONSOLES = "/api/consoles";
    private static final String SNES_CUPS = "/api/cups?console=snes";
    private static final String TWO_CUPS = """
            [{"cup": "MUSHROOM CUP", "started_at": "2026-12-25T14:00:00", "finished": true,
              "races": [{"counted": true}, {"counted": false}, {"counted": true}],
              "leaderboard": [
                {"rank": 1, "competitor": "J2", "character": "YOSHI", "total_points": 18, "is_human": true},
                {"rank": 2, "competitor": "TOAD", "character": "TOAD", "total_points": 12, "is_human": false},
                {"rank": 3, "competitor": "J1", "character": "MARIO", "total_points": 9, "is_human": true}]},
             {"cup": "FLOWER CUP", "started_at": "2026-12-25T15:00:00", "finished": false, "races": [],
              "leaderboard": [
                {"rank": 1, "competitor": "J1", "character": "MARIO", "total_points": 9, "is_human": true}]}]""";

    @Mock
    private MatchValidationService matchValidationService;
    @Mock
    private ResultService resultService;

    private final Map<String, String> answers = new HashMap<>();
    private HttpServer liveService;
    private ConsoleDiscoveryService discoveryService;
    private GameCupService gameCupService;

    @BeforeEach
    void setUp() throws IOException {
        liveService = HttpServer.create(new InetSocketAddress(InetAddress.ofLiteral(LOOPBACK), 0), 0);
        liveService.createContext("/", exchange -> {
            String answer = answers.get(exchange.getRequestURI().toString());
            byte[] body = answer == null ? new byte[0] : answer.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(answer == null ? 404 : 200, body.length == 0 ? -1 : body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        liveService.start();
        answers.put(CONSOLES, """
                {"consoles": [{"console_id": "snes", "console_name": "SNES", "game_title": "SMK"}]}""");
        answers.put(SNES_CUPS, TWO_CUPS);

        discoveryService = new ConsoleDiscoveryService(matchValidationService);
        gameCupService = new GameCupService(
                discoveryService, new LiveServiceClient(Duration.ofSeconds(2)), resultService);
        announce(liveService.getAddress().getPort());
    }

    @AfterEach
    void tearDown() {
        liveService.stop(0);
    }

    @Test
    void onlyThePeopleOfEachCupAreProposedLatestCupFirst() {
        approve();

        List<GameCupDTO> cups = gameCupService.getCups(STATION);

        assertThat(cups).extracting(GameCupDTO::cupName).containsExactly("FLOWER CUP", "MUSHROOM CUP");
        assertThat(cups).extracting(GameCupDTO::finished).containsExactly(false, true);
        GameCupDTO mushroom = cups.getLast();
        assertThat(mushroom.raceCount()).isEqualTo(2);
        assertThat(mushroom.consoleName()).isEqualTo("SNES");
        assertThat(mushroom.results()).extracting(SlotResultDTO::getSlotId).containsExactly("J2", "J1");
        assertThat(mushroom.results()).extracting(SlotResultDTO::getPointsAwarded).containsExactly(18, 9);
        assertThat(mushroom.results()).extracting(SlotResultDTO::isVictory).containsExactly(true, false);
        assertThat(mushroom.results()).extracting(SlotResultDTO::getPlayerId).containsOnlyNulls();
    }

    @Test
    void aCupKeepsItsIdentifierAndTellsThatItIsRecorded() {
        approve();
        String mushroom = GameCupService.requestIdOf(STATION, "snes", "MUSHROOM CUP", "2026-12-25T14:00:00");
        String flower = GameCupService.requestIdOf(STATION, "snes", "FLOWER CUP", "2026-12-25T15:00:00");
        when(resultService.isRecorded(mushroom)).thenReturn(true);
        when(resultService.isRecorded(flower)).thenReturn(false);

        assertThat(mushroom).isNotEqualTo(flower);
        assertThat(gameCupService.getCups(STATION)).extracting(GameCupDTO::recorded).containsExactly(false, true);
    }

    @Test
    void aStationNobodyAcceptedIsNotRead() {
        assertThatThrownBy(() -> gameCupService.getCups(STATION)).isInstanceOf(ConflictException.class);
        assertThatThrownBy(() -> gameCupService.getCups("inconnu")).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void aBeaconCannotMoveAnAcceptedStation() {
        approve();
        int port = liveService.getAddress().getPort();

        announce(port + 1);

        assertThat(discoveryService.requireConsole(STATION).getPort()).isEqualTo(port);
        discoveryService.disconnectConsole(STATION);
        announce(port + 1);
        assertThat(discoveryService.requireConsole(STATION).getPort()).isEqualTo(port + 1);
    }

    @Test
    void anotherPcOpenOnlyToItselfIsNotTakenForThisOne() {
        discoveryService.registerBeacon(
                Map.of("station_id", "autre", "host", LOOPBACK, "port", 8080), "192.0.2.7");

        assertThat(discoveryService.requireConsole("autre").getIpAddress()).isEqualTo("192.0.2.7");
        assertThat(discoveryService.requireConsole(STATION).getIpAddress()).isEqualTo(LOOPBACK);
    }

    @Test
    void theOrganiserIsToldWhyAStationCannotBeRead() {
        approve();

        answers.put(SNES_CUPS, "<html>");
        assertThatThrownBy(() -> gameCupService.getCups(STATION))
                .isInstanceOf(StationUnavailableException.class).hasMessageContaining("illisible");
        answers.remove(SNES_CUPS);
        assertThatThrownBy(() -> gameCupService.getCups(STATION))
                .isInstanceOf(StationUnavailableException.class).hasMessageContaining("404");
        liveService.stop(0);
        assertThatThrownBy(() -> gameCupService.getCups(STATION))
                .isInstanceOf(StationUnavailableException.class).hasMessageContaining("ne répond pas");
    }

    private void announce(int port) {
        discoveryService.registerBeacon(Map.of("station_id", STATION, "host", LOOPBACK, "port", port), LOOPBACK);
    }

    private void approve() {
        discoveryService.approveConsole(STATION, new ConsoleApprovalRequestDTO());
    }
}

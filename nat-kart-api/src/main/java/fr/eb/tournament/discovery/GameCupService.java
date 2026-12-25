package fr.eb.tournament.discovery;

import com.fasterxml.jackson.databind.JsonNode;
import fr.eb.tournament.exception.ConflictException;
import fr.eb.tournament.service.ResultService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Lists the cups played on a station, ready to be given to the players who held the controllers.
 * It reads and proposes: nothing is recorded before the organiser validates.
 */
@Service
@RequiredArgsConstructor
public class GameCupService {

    private static final String REQUEST_ID_PREFIX = "jeu-";
    private static final char SEPARATOR = '\n';

    private final ConsoleDiscoveryService discoveryService;
    private final LiveServiceClient liveService;
    private final ResultService resultService;

    /**
     * Cups of every console of the station, the latest first.
     *
     * @throws ConflictException when nobody has accepted this station yet
     */
    public List<GameCupDTO> getCups(String stationId) {
        DiscoveredConsoleDTO station = discoveryService.requireConsole(stationId);
        if (!ConsoleDiscoveryService.STATUS_APPROVED.equals(station.getStatus())) {
            // Any device of the network can announce a station: only an accepted one is read
            throw new ConflictException("Connectez d'abord ce poste avant de lire ses résultats.");
        }
        List<GameCupDTO> cups = new ArrayList<>();
        for (JsonNode console : liveService.readConsoles(station).path("consoles")) {
            String consoleId = console.path("console_id").asText();
            for (JsonNode cup : liveService.readCups(station, consoleId)) {
                List<SlotResultDTO> results = playersOf(cup);
                if (!results.isEmpty()) {
                    cups.add(describe(station, console, cup, results));
                }
            }
        }
        cups.sort((left, right) -> right.startedAt().compareTo(left.startedAt()));
        return cups;
    }

    private GameCupDTO describe(
            DiscoveredConsoleDTO station, JsonNode console, JsonNode cup, List<SlotResultDTO> results) {
        String consoleId = console.path("console_id").asText();
        String cupName = cup.path("cup").asText();
        String startedAt = cup.path("started_at").asText();
        String requestId = requestIdOf(station.getStationId(), consoleId, cupName, startedAt);
        return new GameCupDTO(
                requestId,
                consoleId,
                console.path("console_name").asText(),
                console.path("game_title").asText(),
                cupName,
                startedAt,
                countedRaces(cup),
                cup.path("finished").asBoolean(false),
                resultService.isRecorded(requestId),
                results);
    }

    /** The same cup always gives the same identifier, even after both programs have been restarted. */
    static String requestIdOf(String stationId, String consoleId, String cupName, String startedAt) {
        String identity = stationId + SEPARATOR + consoleId + SEPARATOR + cupName + SEPARATOR + startedAt;
        return REQUEST_ID_PREFIX + UUID.nameUUIDFromBytes(identity.getBytes(StandardCharsets.UTF_8));
    }

    private static int countedRaces(JsonNode cup) {
        int counted = 0;
        for (JsonNode race : cup.path("races")) {
            if (race.path("counted").asBoolean(true)) {
                counted++;
            }
        }
        return counted;
    }

    private static List<SlotResultDTO> playersOf(JsonNode cup) {
        List<SlotResultDTO> players = new ArrayList<>();
        for (JsonNode line : cup.path("leaderboard")) {
            if (!line.path("is_human").asBoolean(false)) {
                continue;
            }
            int rank = line.path("rank").asInt();
            players.add(SlotResultDTO.builder()
                    // Without a controller number, the live service names the line after the character
                    .slotId(line.path("competitor").asText())
                    .characterName(line.path("character").asText())
                    .rank(rank)
                    .pointsAwarded(line.path("total_points").asInt())
                    .victory(rank == MatchValidationService.FIRST_PLACE_RANK)
                    .build());
        }
        return players;
    }
}

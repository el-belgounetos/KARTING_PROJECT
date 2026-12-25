package fr.eb.tournament.discovery;

import fr.eb.tournament.entity.PlayerEntity;
import fr.eb.tournament.repository.PlayerRepository;
import fr.eb.tournament.service.ResultLine;
import fr.eb.tournament.service.ResultService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Service managing staged session results, score adjustments, and point distribution.
 * It never proposes a rank or points by itself: a value the game did not send stays empty.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MatchValidationService {

    public static final int DEFAULT_SLOTS_COUNT = 4;
    public static final int FIRST_PLACE_RANK = 1;
    public static final int MAX_RANK = 8;
    public static final int MAX_POINTS_PER_MATCH = 100;
    public static final String DEFAULT_SLOT_PREFIX = "J";
    public static final String DEFAULT_STAGE_TITLE = "Session de Tournoi";
    public static final String DEFAULT_CONSOLE_NAME = "Console non précisée";
    public static final String NOTHING_RECEIVED =
            "Rien n'a été reçu du jeu : saisissez la place et les points de chaque joueur.";

    private final ResultService resultService;
    private final PlayerRepository playerRepository;
    private final Map<String, MatchResultValidationDTO> stagedResults = new ConcurrentHashMap<>();

    /**
     * Lists the controllers with the player assigned to each one, without any result.
     */
    public List<SlotResultDTO> buildDefaultSlotResults(
            int slotCount,
            Map<String, String> playerSlots,
            Map<String, Long> playerSlotIds) {

        int totalSlots = slotCount > 0 ? slotCount : DEFAULT_SLOTS_COUNT;
        Map<String, String> safeSlots = playerSlots != null ? playerSlots : Collections.emptyMap();
        Map<String, Long> safeSlotIds = playerSlotIds != null ? playerSlotIds : Collections.emptyMap();

        List<SlotResultDTO> results = new ArrayList<>(totalSlots);
        for (int slot = 1; slot <= totalSlots; slot++) {
            String slotKey = DEFAULT_SLOT_PREFIX + slot;
            results.add(SlotResultDTO.builder()
                    .slotId(slotKey)
                    .playerName(safeSlots.get(slotKey))
                    .playerId(safeSlotIds.get(slotKey))
                    .build());
        }
        return results;
    }

    /**
     * Retrieves existing staged results for a console, or an empty sheet to fill in.
     */
    public MatchResultValidationDTO getOrCreateStagedResults(
            String stationId,
            String gameTitle,
            int slotCount,
            Map<String, String> playerSlots,
            Map<String, Long> playerSlotIds) {

        return stagedResults.computeIfAbsent(stationId, id -> MatchResultValidationDTO.builder()
                .requestId(newRequestId())
                .stationId(stationId)
                .gameTitle(gameTitle != null ? gameTitle : "Session de Jeu")
                .stageOrTrack(DEFAULT_STAGE_TITLE)
                .notice(NOTHING_RECEIVED)
                .results(buildDefaultSlotResults(slotCount, playerSlots, playerSlotIds))
                .build());
    }

    /**
     * Explicitly stages results for a station. Adjusting a match keeps its identifier.
     */
    public void stageResults(String stationId, MatchResultValidationDTO results) {
        if (stationId == null || results == null) {
            return;
        }
        stagedResults.compute(stationId, (id, previous) -> {
            if (isBlank(results.getRequestId())) {
                results.setRequestId(previous != null ? previous.getRequestId() : newRequestId());
            }
            return results;
        });
    }

    /**
     * Validates scores and commits tournament points to players: all of them or none.
     *
     * @return false when this match had already been committed: nothing is added
     */
    public boolean commitMatchResults(MatchResultValidationDTO match) {
        if (match == null || match.getResults() == null) {
            throw new IllegalArgumentException("Aucun résultat à valider.");
        }
        String requestId = match.getRequestId();
        if (isBlank(requestId)) {
            throw new IllegalArgumentException("Identifiant du match absent (requestId) : "
                    + "rechargez les résultats du poste avant de valider.");
        }

        boolean added = resultService.addResults(requestId, toResultLines(match));
        if (match.getStationId() != null) {
            // Only this match: a late second sending must not erase the next one
            stagedResults.computeIfPresent(match.getStationId(),
                    (id, staged) -> requestId.equals(staged.getRequestId()) ? null : staged);
        }
        log.info("[SCORING] Match {} of station {}: {}", requestId, match.getStationId(),
                added ? "points awarded" : "already recorded");
        return added;
    }

    /**
     * Checks the whole match before anything is written.
     */
    private List<ResultLine> toResultLines(MatchResultValidationDTO match) {
        String consoleName = firstNonBlank(match.getConsoleName(), DEFAULT_CONSOLE_NAME);
        String cupName = firstNonBlank(match.getStageOrTrack(), match.getGameTitle(), DEFAULT_STAGE_TITLE);
        Set<Long> players = new HashSet<>();
        Map<Integer, Integer> pointsByRank = new HashMap<>();
        List<ResultLine> lines = new ArrayList<>();

        for (SlotResultDTO slot : match.getResults()) {
            if (isEmpty(slot)) {
                continue;
            }
            requireValidScore(slot);
            Long playerId = resolvePlayerId(slot);
            if (!players.add(playerId)) {
                throw refused(slot, "ce joueur est déjà sur une autre manette");
            }
            Integer pointsAtRank = pointsByRank.putIfAbsent(slot.getRank(), slot.getPointsAwarded());
            if (pointsAtRank != null && !pointsAtRank.equals(slot.getPointsAwarded())) {
                // Two tied players share a place; with other points one of the places is wrong
                throw refused(slot, "la place " + slot.getRank() + " est déjà donnée à une autre manette, avec d'autres points");
            }
            lines.add(new ResultLine(playerId, slot.getPointsAwarded(), slot.getRank() == FIRST_PLACE_RANK,
                    consoleName, match.getConsolePicture(), cupName, match.getCupPicture()));
        }
        if (lines.isEmpty()) {
            throw new IllegalArgumentException("Aucun résultat à valider : aucune manette n'est remplie.");
        }
        return lines;
    }

    private static boolean isEmpty(SlotResultDTO slot) {
        return slot.getPlayerId() == null && isBlank(slot.getPlayerName())
                && slot.getRank() == null && slot.getPointsAwarded() == null && !slot.isVictory();
    }

    private static void requireValidScore(SlotResultDTO slot) {
        Integer rank = slot.getRank();
        Integer points = slot.getPointsAwarded();
        if (rank == null || points == null) {
            throw refused(slot, "il manque la place ou les points");
        }
        if (rank < FIRST_PLACE_RANK || rank > MAX_RANK) {
            throw refused(slot, "la place doit être comprise entre " + FIRST_PLACE_RANK + " et " + MAX_RANK);
        }
        if (points < 0 || points > MAX_POINTS_PER_MATCH) {
            throw refused(slot, "les points doivent être compris entre 0 et " + MAX_POINTS_PER_MATCH);
        }
        if (slot.isVictory() && rank != FIRST_PLACE_RANK) {
            throw refused(slot, "victoire cochée pour la place " + rank);
        }
    }

    private Long resolvePlayerId(SlotResultDTO slot) {
        if (slot.getPlayerId() != null) {
            return slot.getPlayerId();
        }
        if (isBlank(slot.getPlayerName())) {
            throw refused(slot, "aucun joueur n'est affecté");
        }
        return playerRepository.findByPseudo(slot.getPlayerName())
                .map(PlayerEntity::getId)
                .orElseThrow(() -> refused(slot, "aucun joueur inscrit ne s'appelle « " + slot.getPlayerName() + " »"));
    }

    private static IllegalArgumentException refused(SlotResultDTO slot, String reason) {
        return new IllegalArgumentException("Manette " + firstNonBlank(slot.getSlotId(), "sans numéro")
                + " : " + reason + ". Rien n'a été enregistré.");
    }

    private static String newRequestId() {
        return UUID.randomUUID().toString();
    }

    private static boolean isBlank(String text) {
        return text == null || text.isBlank();
    }

    private static String firstNonBlank(String... candidates) {
        for (String candidate : candidates) {
            if (!isBlank(candidate)) {
                return candidate;
            }
        }
        return null;
    }
}

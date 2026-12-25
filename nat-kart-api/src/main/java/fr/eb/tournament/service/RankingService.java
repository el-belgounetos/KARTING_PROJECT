package fr.eb.tournament.service;

import fr.eb.tournament.dto.RankingDTO;
import fr.eb.tournament.entity.HistoryEntity;
import fr.eb.tournament.entity.PlayerEntity;
import fr.eb.tournament.entity.RankingEntity;
import fr.eb.tournament.event.RankingUpdatedEvent;
import fr.eb.tournament.repository.HistoryRepository;
import fr.eb.tournament.repository.PlayerRepository;
import fr.eb.tournament.repository.RankingRepository;
import fr.eb.tournament.exception.ResourceNotFoundException;
import fr.eb.tournament.mapper.RankingMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Service for managing player rankings and scores.
 */
@Service
@RequiredArgsConstructor
public class RankingService {

    private final RankingRepository rankingRepository;
    private final PlayerRepository playerRepository;
    private final HistoryRepository historyRepository;
    private final RankingMapper rankingMapper;
    private final ApplicationEventPublisher eventPublisher;

    /**
     * Get all rankings from first to last, see RankingOrder.
     *
     * @return List of ranking DTOs
     */
    public List<RankingDTO> getAllRanks() {
        return currentStandings().stream()
                .map(standing -> {
                    RankingEntity entity = standing.ranking();
                    RankingDTO dto = rankingMapper.toDTO(entity);
                    dto.setRank(standing.rank());
                    // Set total games (not handled by mapper to avoid repository dependency)
                    Long count = historyRepository.countByPlayer(entity.getPlayer());
                    dto.setTotalGames(count != null ? count.intValue() : 0);
                    return dto;
                })
                .toList();
    }

    /**
     * Replace the points and victories of a player. To add a result, use ResultService:
     * a total sent by a screen erases what another one has just added.
     *
     * @param playerId  The player's ID
     * @param newPoints New points value
     * @param victory   New victory count
     */
    @Transactional
    public void updatePointsByPlayerId(@NonNull Long playerId, int newPoints, int victory) {
        lockRankings();
        // Find player by ID
        PlayerEntity player = playerRepository.findById(playerId)
                .orElseThrow(() -> new ResourceNotFoundException("Player not found with id: " + playerId));

        // Find or create ranking for this player
        RankingEntity ranking = rankingRepository.findByPlayer(player)
                .orElseGet(() -> {
                    RankingEntity newRanking = new RankingEntity();
                    newRanking.setPlayer(player);
                    newRanking.setPoints(0);
                    newRanking.setVictory(0);
                    newRanking.setRank(0);
                    return newRanking;
                });

        // Update points and victories
        ranking.setPoints(newPoints);
        ranking.setVictory(victory);
        rankingRepository.save(ranking);

        // Recalculate ranks
        this.rerankEveryone();
    }

    /**
     * Incrementally add points and optionally a victory to a player's tournament rank.
     *
     * @param playerId    The player's ID
     * @param pointsToAdd Points to add to current total
     * @param isVictory   Whether this session was won
     */
    @Transactional
    public void addPointsToPlayer(@NonNull Long playerId, int pointsToAdd, boolean isVictory) {
        lockRankings();
        PlayerEntity player = playerRepository.findById(playerId)
                .orElseThrow(() -> new ResourceNotFoundException("Player not found with id: " + playerId));

        RankingEntity ranking = rankingRepository.findByPlayer(player)
                .orElseGet(() -> {
                    RankingEntity newRanking = new RankingEntity();
                    newRanking.setPlayer(player);
                    newRanking.setPoints(0);
                    newRanking.setVictory(0);
                    newRanking.setRank(0);
                    return newRanking;
                });

        int newPoints = ranking.getPoints() + pointsToAdd;
        if (newPoints < 0) {
            throw new IllegalArgumentException("Impossible de retirer " + -pointsToAdd
                    + " points : ce joueur n'en a que " + ranking.getPoints() + ". Rien n'a été enregistré.");
        }
        ranking.setPoints(newPoints);
        if (isVictory) {
            ranking.setVictory(ranking.getVictory() + 1);
        }
        rankingRepository.save(ranking);
        this.rerankEveryone();
    }

    /**
     * Create a new ranking entry for a player.
     *
     * @param playerId The player's ID
     */
    @Transactional
    public void createRankingEntry(@NonNull Long playerId) {
        lockRankings();
        PlayerEntity player = playerRepository.findById(playerId)
                .orElseThrow(() -> new ResourceNotFoundException("Player not found with id: " + playerId));

        // Check if ranking already exists
        if (rankingRepository.findByPlayer(player).isPresent()) {
            throw new RuntimeException("Ranking already exists for player: " + player.getPseudo());
        }

        RankingEntity ranking = new RankingEntity();
        ranking.setPlayer(player);
        ranking.setPoints(0);
        ranking.setVictory(0);
        ranking.setRank(0);
        rankingRepository.save(ranking);

        this.rerankEveryone();
    }

    /**
     * Delete ranking entry for a player.
     *
     * @param playerPseudo The player's pseudo
     */
    @SuppressWarnings("null")
    @Transactional
    public void deleteRankingEntry(String playerPseudo) {
        lockRankings();
        PlayerEntity player = playerRepository.findByPseudo(playerPseudo)
                .orElseThrow(() -> new ResourceNotFoundException("Player not found: " + playerPseudo));

        RankingEntity ranking = rankingRepository.findByPlayer(player)
                .orElseThrow(() -> new ResourceNotFoundException("Ranking not found for player: " + playerPseudo));
        rankingRepository.delete(ranking);
        this.rerankEveryone();
    }

    /**
     * Clear all rankings.
     */
    @Transactional
    public void clearRanking() {
        rankingRepository.deleteAll();
    }

    /**
     * Recalculate ranks for all players, see RankingOrder.
     */
    @SuppressWarnings("null")
    @Transactional
    public void rerankEveryone() {
        List<RankingEntity> rankings = currentStandings().stream()
                .map(standing -> {
                    standing.ranking().setRank(standing.rank());
                    return standing.ranking();
                })
                .toList();

        rankingRepository.saveAll(rankings);
        eventPublisher.publishEvent(new RankingUpdatedEvent());
    }

    /**
     * Keeps every other score change waiting until the end of the current transaction.
     * A change rewrites the rank of all the players: without it, two changes made together erase each other.
     */
    @Transactional
    public void lockRankings() {
        rankingRepository.findAllForUpdate();
    }

    private List<RankingOrder.Standing> currentStandings() {
        Map<Long, Integer> lastResultPoints = historyRepository.findLastResultOfEachPlayer().stream()
                .collect(Collectors.toMap(history -> history.getPlayer().getId(), HistoryEntity::getPoints));
        return RankingOrder.standings(rankingRepository.findAllByOrderByPointsDesc(), lastResultPoints);
    }

    /**
     * Adjust points and victories for a player (used when deleting history).
     * Applies deltas to current values.
     *
     * @param playerId     The player's ID
     * @param pointsDelta  Points to add (negative to subtract)
     * @param victoryDelta Victories to add (negative to subtract)
     */
    @Transactional
    public void adjustPoints(@NonNull Long playerId, int pointsDelta, int victoryDelta) {
        lockRankings();
        PlayerEntity player = playerRepository.findById(playerId)
                .orElseThrow(() -> new ResourceNotFoundException("Player not found with id: " + playerId));

        RankingEntity ranking = rankingRepository.findByPlayer(player)
                .orElseThrow(
                        () -> new ResourceNotFoundException("Ranking not found for player: " + player.getPseudo()));

        // Apply deltas
        ranking.setPoints(ranking.getPoints() + pointsDelta);
        ranking.setVictory(ranking.getVictory() + victoryDelta);

        rankingRepository.save(ranking);

        // Recalculate ranks
        this.rerankEveryone();
    }
}

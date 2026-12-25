package fr.eb.tournament.service;

import fr.eb.tournament.entity.RankingEntity;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * The tie rule of the tournament, in one place:
 * more points, then more victories, then the better last result, then a SHARED rank (1, 1, 3).
 * The number of the player never decides.
 *
 * <p>The place in the last race is not stored: the points of the last result stand for it.
 */
final class RankingOrder {

    /** A player who has not played yet comes after one who scored zero. */
    static final int NO_RESULT = -1;

    record Standing(RankingEntity ranking, int rank) {
    }

    private RankingOrder() {
    }

    /**
     * @param rankings         the rankings, in any order
     * @param lastResultPoints points of the last result of each player, by player identifier
     * @return the rankings from first to last with their rank
     */
    static List<Standing> standings(List<RankingEntity> rankings, Map<Long, Integer> lastResultPoints) {
        Comparator<RankingEntity> fromBest = Comparator
                .<RankingEntity>comparingInt(ranking -> ranking.getPoints())
                .thenComparingInt(ranking -> ranking.getVictory())
                .thenComparingInt(ranking -> lastResultPoints.getOrDefault(ranking.getPlayer().getId(), NO_RESULT))
                .reversed();
        // Alphabetical order inside a shared rank, so that the list does not move between two displays
        Comparator<String> byPseudo = Comparator.nullsLast(Comparator.naturalOrder());
        List<RankingEntity> sorted = rankings.stream()
                .sorted(fromBest.thenComparing(ranking -> ranking.getPlayer().getPseudo(), byPseudo))
                .toList();

        List<Standing> standings = new ArrayList<>(sorted.size());
        for (int i = 0; i < sorted.size(); i++) {
            boolean tied = i > 0 && fromBest.compare(sorted.get(i - 1), sorted.get(i)) == 0;
            standings.add(new Standing(sorted.get(i), tied ? standings.get(i - 1).rank() : i + 1));
        }
        return standings;
    }
}

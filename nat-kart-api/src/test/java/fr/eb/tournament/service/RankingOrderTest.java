package fr.eb.tournament.service;

import fr.eb.tournament.entity.RankingEntity;
import fr.eb.tournament.service.RankingOrder.Standing;
import fr.eb.tournament.support.TestFixtures;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class RankingOrderTest {

    private static final long ALICE = 1L;
    private static final long BOB = 2L;
    private static final long CHLOE = 3L;
    private static final int TOTAL = 27;

    @Test
    void moreVictoriesSeparateTwoTiedPlayers() {
        List<Standing> standings = RankingOrder.standings(
                List.of(ranking(ALICE, "Alice", TOTAL, 0), ranking(BOB, "Bob", TOTAL, 1)), Map.of());

        assertThat(pseudos(standings)).containsExactly("Bob", "Alice");
        assertThat(ranks(standings)).containsExactly(1, 2);
    }

    @Test
    void betterLastResultSeparatesPlayersTiedOnPointsAndVictories() {
        List<Standing> standings = RankingOrder.standings(
                List.of(ranking(ALICE, "Alice", TOTAL, 1), ranking(BOB, "Bob", TOTAL, 1)),
                Map.of(ALICE, 8, BOB, 12));

        assertThat(pseudos(standings)).containsExactly("Bob", "Alice");
        assertThat(ranks(standings)).containsExactly(1, 2);
    }

    @Test
    void playersStillTiedShareTheirRankAndTheNextOneIsSkipped() {
        List<RankingEntity> tied = List.of(
                ranking(CHLOE, "Chloe", TOTAL - 1, 1),
                ranking(BOB, "Bob", TOTAL, 1),
                ranking(ALICE, "Alice", TOTAL, 1));
        Map<Long, Integer> sameLastResult = Map.of(ALICE, 12, BOB, 12, CHLOE, 15);

        List<Standing> standings = RankingOrder.standings(tied, sameLastResult);

        assertThat(pseudos(standings)).containsExactly("Alice", "Bob", "Chloe");
        assertThat(ranks(standings)).containsExactly(1, 1, 3);
        assertThat(pseudos(RankingOrder.standings(tied.reversed(), sameLastResult)))
                .containsExactly("Alice", "Bob", "Chloe");
    }

    private static RankingEntity ranking(long playerId, String pseudo, int points, int victories) {
        RankingEntity ranking = TestFixtures.rankingEntity(
                playerId, TestFixtures.playerEntity(playerId, pseudo, null, null), points);
        ranking.setVictory(victories);
        return ranking;
    }

    private static List<String> pseudos(List<Standing> standings) {
        return standings.stream().map(standing -> standing.ranking().getPlayer().getPseudo()).toList();
    }

    private static List<Integer> ranks(List<Standing> standings) {
        return standings.stream().map(Standing::rank).toList();
    }
}

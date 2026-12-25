package fr.eb.tournament.service;

import fr.eb.tournament.dto.PlayerDTO;
import fr.eb.tournament.dto.RankingDTO;
import fr.eb.tournament.exception.ConflictException;
import fr.eb.tournament.exception.ResourceNotFoundException;
import fr.eb.tournament.repository.ProcessedRequestRepository;
import fr.eb.tournament.support.TestFixtures;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * With the real database: these rules live in the transaction, a mock would prove nothing.
 */
@SpringBootTest
class ResultServiceIntegrationTest {

    private static final int FIRST_POINTS = 15;
    private static final int SECOND_POINTS = 8;
    private static final int THREADS = 8;

    @Autowired
    private ResultService resultService;
    @Autowired
    private PlayerService playerService;
    @Autowired
    private RankingService rankingService;
    @Autowired
    private HistoryService historyService;
    @Autowired
    private ProcessedRequestRepository processedRequestRepository;

    private long alice;
    private long bob;

    @BeforeEach
    void setUp() {
        processedRequestRepository.deleteAll();
        playerService.deleteAllPlayers();
        alice = createPlayer("Alice");
        bob = createPlayer("Bob");
    }

    @Test
    void aResultIsAddedToTheTotalAndToTheHistory() {
        assertThat(resultService.addResults("r1", List.of(line(alice, FIRST_POINTS, true)))).isTrue();
        assertThat(resultService.addResults("r2", List.of(line(alice, SECOND_POINTS, false)))).isTrue();

        RankingDTO ranking = rankingOf(alice);
        assertThat(ranking.getPoints()).isEqualTo(FIRST_POINTS + SECOND_POINTS);
        assertThat(ranking.getVictory()).isEqualTo(1);
        assertThat(ranking.getTotalGames()).isEqualTo(2);
    }

    @Test
    void theSameRequestSentTwiceCountsOnce() {
        List<ResultLine> lines = List.of(line(alice, FIRST_POINTS, true));

        assertThat(resultService.addResults("r1", lines)).isTrue();
        assertThat(resultService.addResults("r1", lines)).isFalse();

        assertThat(rankingOf(alice).getPoints()).isEqualTo(FIRST_POINTS);
        assertThat(rankingOf(alice).getTotalGames()).isEqualTo(1);
    }

    @Test
    void theSameRequestWithOtherValuesIsRefused() {
        resultService.addResults("r1", List.of(line(alice, FIRST_POINTS, true)));

        assertThatThrownBy(() -> resultService.addResults("r1", List.of(line(alice, SECOND_POINTS, false))))
                .isInstanceOf(ConflictException.class);
        assertThat(rankingOf(alice).getPoints()).isEqualTo(FIRST_POINTS);
    }

    @Test
    void nothingIsWrittenWhenOnePlayerIsUnknownAndTheRequestCanBeCorrected() {
        List<ResultLine> wrong = List.of(
                line(alice, FIRST_POINTS, true), line(bob + TestFixtures.MISSING_ID, SECOND_POINTS, false));

        assertThatThrownBy(() -> resultService.addResults("r1", wrong))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThat(rankingOf(alice).getPoints()).isZero();
        assertThat(historyService.getPlayerHistoryByPlayerId(alice)).isEmpty();

        assertThat(resultService.addResults("r1",
                List.of(line(alice, FIRST_POINTS, true), line(bob, SECOND_POINTS, false)))).isTrue();
        assertThat(rankingOf(bob).getPoints()).isEqualTo(SECOND_POINTS);
    }

    @Test
    void aCorrectionCannotMakeTheTotalNegative() {
        resultService.addResults("r1", List.of(line(alice, SECOND_POINTS, false)));

        assertThatThrownBy(() -> resultService.addResults("r2", List.of(line(alice, -FIRST_POINTS, false))))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(rankingOf(alice).getPoints()).isEqualTo(SECOND_POINTS);
        assertThat(rankingOf(alice).getTotalGames()).isEqualTo(1);
    }

    @Test
    void resultsSentTogetherAreAllCounted() throws Exception {
        List<Callable<Boolean>> sendings = new ArrayList<>();
        for (int i = 0; i < THREADS; i++) {
            String requestId = "r" + i;
            long player = i % 2 == 0 ? alice : bob;
            sendings.add(() -> resultService.addResults(requestId, List.of(line(player, FIRST_POINTS, false))));
        }

        assertThat(sendTogether(sendings)).containsOnly(true);

        assertThat(rankingOf(alice).getPoints()).isEqualTo(FIRST_POINTS * THREADS / 2);
        assertThat(rankingOf(bob).getPoints()).isEqualTo(FIRST_POINTS * THREADS / 2);
    }

    @Test
    void aDoubleClickHandledByTwoThreadsCountsOnce() throws Exception {
        Callable<Boolean> sending =
                () -> resultService.addResults("r1", List.of(line(alice, FIRST_POINTS, true)));

        assertThat(sendTogether(List.of(sending, sending))).containsExactlyInAnyOrder(true, false);

        assertThat(rankingOf(alice).getPoints()).isEqualTo(FIRST_POINTS);
    }

    @Test
    void theLastResultSeparatesTiedPlayersUntilItIsDeleted() {
        resultService.addResults("r1", List.of(line(alice, FIRST_POINTS, false)));
        resultService.addResults("r2", List.of(line(alice, SECOND_POINTS, false)));
        resultService.addResults("r3", List.of(line(bob, SECOND_POINTS, false)));
        resultService.addResults("r4", List.of(line(bob, FIRST_POINTS, false)));

        assertThat(rankingOf(bob).getRank()).isEqualTo(1);
        assertThat(rankingOf(alice).getRank()).isEqualTo(2);

        deleteLastResult(alice);
        deleteLastResult(bob);
        resultService.addResults("r5", List.of(line(bob, FIRST_POINTS - SECOND_POINTS, false)));

        // 15 points each, and the last result of Alice (15) is now better than the one of Bob (7)
        assertThat(rankingOf(alice).getRank()).isEqualTo(1);
        assertThat(rankingOf(bob).getRank()).isEqualTo(2);
    }

    @Test
    void playersWhoHaveNotPlayedShareTheFirstRank() {
        assertThat(rankingService.getAllRanks()).extracting(RankingDTO::getRank).containsExactly(1, 1);
    }

    private void deleteLastResult(long playerId) {
        historyService.getPlayerHistoryByPlayerId(playerId).stream()
                .mapToInt(history -> history.getId())
                .max()
                .ifPresent(historyService::deleteHistoryById);
    }

    private static List<Boolean> sendTogether(List<Callable<Boolean>> sendings) throws Exception {
        try (ExecutorService executor = Executors.newFixedThreadPool(sendings.size())) {
            List<Boolean> outcomes = new ArrayList<>();
            for (Future<Boolean> outcome : executor.invokeAll(sendings)) {
                outcomes.add(outcome.get());
            }
            return outcomes;
        }
    }

    private long createPlayer(String pseudo) {
        PlayerDTO player = TestFixtures.playerDto(null, pseudo, null, null);
        playerService.createPlayer(player);
        return player.getId();
    }

    private RankingDTO rankingOf(long playerId) {
        return rankingService.getAllRanks().stream()
                .filter(ranking -> ranking.getPlayerId() == playerId)
                .findFirst()
                .orElseThrow();
    }

    private static ResultLine line(long playerId, int points, boolean victory) {
        return new ResultLine(playerId, points, victory, "SNES", "snes.png", "Mushroom", "mushroom.png");
    }
}

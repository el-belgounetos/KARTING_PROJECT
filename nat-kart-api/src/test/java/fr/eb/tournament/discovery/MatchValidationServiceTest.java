package fr.eb.tournament.discovery;

import fr.eb.tournament.repository.PlayerRepository;
import fr.eb.tournament.service.ResultLine;
import fr.eb.tournament.service.ResultService;
import fr.eb.tournament.support.TestFixtures;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MatchValidationServiceTest {

    private static final String STATION = "station-1";
    private static final String REQUEST = "match-1";
    private static final long ALICE = 10L;
    private static final long BOB = 20L;
    private static final int FIRST_POINTS = 15;
    private static final int SECOND_POINTS = 12;

    @Mock
    private ResultService resultService;
    @Mock
    private PlayerRepository playerRepository;

    private MatchValidationService validationService;

    @BeforeEach
    void setUp() {
        validationService = new MatchValidationService(resultService, playerRepository);
    }

    @Test
    void nothingIsInventedWhenTheGameSentNothing() {
        MatchResultValidationDTO staged = validationService.getOrCreateStagedResults(
                STATION, "SMK", 4, Map.of("J1", "Alice"), Map.of("J1", ALICE));

        assertThat(staged.getNotice()).isEqualTo(MatchValidationService.NOTHING_RECEIVED);
        assertThat(staged.getRequestId()).isNotBlank();
        assertThat(staged.getResults()).hasSize(4).allSatisfy(slot -> {
            assertThat(slot.getRank()).isNull();
            assertThat(slot.getPointsAwarded()).isNull();
            assertThat(slot.isVictory()).isFalse();
        });
        assertThat(staged.getResults().getFirst().getPlayerName()).isEqualTo("Alice");
        assertThat(staged.getResults().getFirst().getPlayerId()).isEqualTo(ALICE);
        assertThat(staged.getResults().getLast().getPlayerName()).isNull();
    }

    @Test
    void anEmptySheetCannotBeCommitted() {
        MatchResultValidationDTO staged = validationService.getOrCreateStagedResults(
                STATION, "SMK", 4, Map.of(), Map.of());

        assertThatThrownBy(() -> validationService.commitMatchResults(staged))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("aucune manette n'est remplie");
        verifyNoInteractions(resultService);
    }

    @Test
    void commitSendsAllThePlayersInOneRequestByIdOrPseudo() {
        when(playerRepository.findByPseudo("Bob"))
                .thenReturn(Optional.of(TestFixtures.playerEntity(BOB, "Bob", null, null)));
        MatchResultValidationDTO match = match(
                slot("J1").playerId(ALICE).rank(2).pointsAwarded(SECOND_POINTS).build(),
                slot("J2").playerName("Bob").rank(1).pointsAwarded(FIRST_POINTS).build(),
                slot("J3").build());

        validationService.commitMatchResults(match);

        verify(resultService).addResults(REQUEST, List.of(
                new ResultLine(ALICE, SECOND_POINTS, false, "SNES", null, "Mushroom", null),
                new ResultLine(BOB, FIRST_POINTS, true, "SNES", null, "Mushroom", null)));
    }

    @Test
    void anUnknownPseudoIsReportedAndNothingIsWritten() {
        when(playerRepository.findByPseudo("Fantome")).thenReturn(Optional.empty());

        assertRefused("Fantome",
                slot("J1").playerId(ALICE).rank(1).pointsAwarded(FIRST_POINTS).build(),
                slot("J2").playerName("Fantome").rank(2).pointsAwarded(SECOND_POINTS).build());
    }

    @Test
    void anImpossibleMatchIsRefusedBeforeAnythingIsWritten() {
        SlotResultDTO first = slot("J1").playerId(ALICE).rank(1).pointsAwarded(FIRST_POINTS).build();

        assertRefused("déjà sur une autre manette",
                first, slot("J2").playerId(ALICE).rank(2).pointsAwarded(SECOND_POINTS).build());
        assertRefused("déjà donnée à une autre manette",
                first, slot("J2").playerId(BOB).rank(1).pointsAwarded(SECOND_POINTS).build());
        assertRefused("il manque la place ou les points", first, slot("J2").playerId(BOB).rank(2).build());
        assertRefused("aucun joueur n'est affecté",
                first, slot("J2").rank(2).pointsAwarded(SECOND_POINTS).build());
        assertRefused("compris entre 0 et",
                first, slot("J2").playerId(BOB).rank(2).pointsAwarded(-1).build());
        assertRefused("comprise entre 1 et", slot("J1").playerId(ALICE).rank(0).pointsAwarded(0).build());
        assertRefused("victoire cochée",
                slot("J1").playerId(ALICE).rank(2).pointsAwarded(SECOND_POINTS).victory(true).build());
    }

    @Test
    void twoTiedPlayersShareAPlaceAndTheImagesFollow() {
        MatchResultValidationDTO match = match(
                slot("J1").playerId(ALICE).rank(1).pointsAwarded(FIRST_POINTS).build(),
                slot("J2").playerId(BOB).rank(1).pointsAwarded(FIRST_POINTS).build());
        match.setConsolePicture("snes.png");
        match.setCupPicture("mushroom.png");

        validationService.commitMatchResults(match);

        verify(resultService).addResults(REQUEST, List.of(
                new ResultLine(ALICE, FIRST_POINTS, true, "SNES", "snes.png", "Mushroom", "mushroom.png"),
                new ResultLine(BOB, FIRST_POINTS, true, "SNES", "snes.png", "Mushroom", "mushroom.png")));
    }

    @Test
    void aMatchWithoutIdentifierOrResultsIsRefused() {
        MatchResultValidationDTO match = match(slot("J1").playerId(ALICE).rank(1).pointsAwarded(1).build());
        match.setRequestId(null);

        assertThatThrownBy(() -> validationService.commitMatchResults(match)).hasMessageContaining("requestId");
        assertThatThrownBy(() -> validationService.commitMatchResults(null))
                .isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(resultService);
    }

    @Test
    void aLateSecondSendingLeavesTheNextMatchInPlace() {
        MatchResultValidationDTO first = validationService.getOrCreateStagedResults(
                STATION, "SMK", 1, Map.of(), Map.of("J1", ALICE));
        first.getResults().getFirst().setRank(1);
        first.getResults().getFirst().setPointsAwarded(FIRST_POINTS);
        validationService.commitMatchResults(first);

        MatchResultValidationDTO next = validationService.getOrCreateStagedResults(
                STATION, "SMK", 1, Map.of(), Map.of("J1", ALICE));
        validationService.commitMatchResults(first);

        assertThat(next.getRequestId()).isNotEqualTo(first.getRequestId());
        assertThat(validationService.getOrCreateStagedResults(STATION, "SMK", 1, Map.of(), Map.of()))
                .isSameAs(next);
    }

    @Test
    void adjustingAMatchKeepsItsIdentifier() {
        MatchResultValidationDTO staged = validationService.getOrCreateStagedResults(
                STATION, "SMK", 1, Map.of(), Map.of());
        MatchResultValidationDTO adjusted = match(slot("J1").playerId(ALICE).build());
        adjusted.setRequestId(null);

        validationService.stageResults(STATION, adjusted);

        assertThat(adjusted.getRequestId()).isEqualTo(staged.getRequestId());
    }

    private void assertRefused(String reason, SlotResultDTO... slots) {
        assertThatThrownBy(() -> validationService.commitMatchResults(match(slots)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining(reason)
                .hasMessageContaining("Rien n'a été enregistré");
        verifyNoInteractions(resultService);
    }

    private static SlotResultDTO.SlotResultDTOBuilder slot(String slotId) {
        return SlotResultDTO.builder().slotId(slotId);
    }

    private static MatchResultValidationDTO match(SlotResultDTO... slots) {
        return MatchResultValidationDTO.builder()
                .requestId(REQUEST)
                .stationId(STATION)
                .consoleName("SNES")
                .stageOrTrack("Mushroom")
                .results(List.of(slots))
                .build();
    }
}

package fr.eb.tournament.discovery;

import fr.eb.tournament.entity.PlayerEntity;
import fr.eb.tournament.repository.PlayerRepository;
import fr.eb.tournament.service.RankingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MatchValidationServiceTest {

    @Mock
    private RankingService rankingService;
    @Mock
    private PlayerRepository playerRepository;

    private MatchValidationService validationService;

    @BeforeEach
    void setUp() {
        validationService = new MatchValidationService(rankingService, playerRepository);
    }

    @Test
    void buildDefaultSlotResultsUsesStandardPointsAndFirstPlaceVictory() {
        List<SlotResultDTO> slots = validationService.buildDefaultSlotResults(
                4,
                Map.of("J1", "Alice", "J2", "Bob"),
                Map.of("J1", 10L));

        assertEquals(4, slots.size());
        assertEquals(15, slots.get(0).getPointsAwarded());
        assertTrue(slots.get(0).isVictory());
        assertEquals(10L, slots.get(0).getPlayerId());
        assertEquals("Bob", slots.get(1).getPlayerName());
        assertEquals(12, slots.get(1).getPointsAwarded());
    }

    @Test
    void commitMatchResultsAwardsPointsByIdAndPseudoFallback() {
        PlayerEntity bob = new PlayerEntity();
        bob.setId(20L);
        bob.setPseudo("Bob");
        when(playerRepository.findByPseudo("Bob")).thenReturn(Optional.of(bob));

        MatchResultValidationDTO dto = MatchResultValidationDTO.builder()
                .stationId("station-1")
                .results(List.of(
                        SlotResultDTO.builder().playerId(10L).pointsAwarded(15).victory(true).build(),
                        SlotResultDTO.builder().playerName("Bob").pointsAwarded(12).victory(false).build()))
                .build();

        validationService.commitMatchResults(dto);

        verify(rankingService).addPointsToPlayer(10L, 15, true);
        verify(rankingService).addPointsToPlayer(20L, 12, false);
    }

    @Test
    void commitMatchResultsRejectsNullPayload() {
        assertThrows(IllegalArgumentException.class, () -> validationService.commitMatchResults(null));
    }
}

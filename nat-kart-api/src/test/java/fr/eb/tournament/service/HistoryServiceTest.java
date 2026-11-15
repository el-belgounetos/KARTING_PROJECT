package fr.eb.tournament.service;

import fr.eb.tournament.dto.HistoryDTO;
import fr.eb.tournament.entity.HistoryEntity;
import fr.eb.tournament.entity.PlayerEntity;
import fr.eb.tournament.exception.ResourceNotFoundException;
import fr.eb.tournament.mapper.HistoryMapper;
import fr.eb.tournament.repository.HistoryRepository;
import fr.eb.tournament.repository.PlayerRepository;
import fr.eb.tournament.support.TestFixtures;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class HistoryServiceTest {

    private static final int VICTORY_DELTA = -1;

    @Mock
    private HistoryRepository historyRepository;
    @Mock
    private PlayerRepository playerRepository;
    @Mock
    private RankingService rankingService;
    @Mock
    private HistoryMapper historyMapper;

    private HistoryService historyService;

    @BeforeEach
    void setUp() {
        historyService = new HistoryService(historyRepository, playerRepository, rankingService, historyMapper);
    }

    @Test
    void getPlayerHistory_mapsAllEntities() {
        HistoryEntity entity = new HistoryEntity();
        HistoryDTO dto = new HistoryDTO();
        when(historyRepository.findAll()).thenReturn(List.of(entity));
        when(historyMapper.toDTO(entity)).thenReturn(dto);

        List<HistoryDTO> result = historyService.getPlayerHistory();

        assertEquals(1, result.size());
        verify(historyRepository).findAll();
    }

    @Test
    void getPlayerHistoryByPlayerName_returnsEmptyOnBlankAndQueriesOnValidName() {
        assertTrue(historyService.getPlayerHistoryByPlayerName("   ").isEmpty());
        verifyNoInteractions(historyRepository);

        PlayerEntity player = TestFixtures.playerEntity(TestFixtures.SECONDARY_ID, "Mario", null, null);
        HistoryEntity entity = TestFixtures.historyEntity(
                TestFixtures.DEFAULT_ID, player, TestFixtures.DEFAULT_POINTS, true);
        HistoryDTO dto = TestFixtures.historyDto(
                TestFixtures.SECONDARY_ID, "Mario", TestFixtures.DEFAULT_POINTS, true);

        when(historyRepository.findByPlayer_NameContainingIgnoreCase("Mario")).thenReturn(List.of(entity));
        when(historyMapper.toDTO(entity)).thenReturn(dto);

        assertEquals(1, historyService.getPlayerHistoryByPlayerName("Mario").size());
    }

    @Test
    void getPlayerHistoryByPlayerId_handlesNullAndValidId() {
        assertTrue(historyService.getPlayerHistoryByPlayerId(null).isEmpty());

        PlayerEntity player = TestFixtures.playerEntity(TestFixtures.SECONDARY_ID, "Mario", null, null);
        HistoryEntity entity = TestFixtures.historyEntity(
                TestFixtures.DEFAULT_ID, player, TestFixtures.DEFAULT_POINTS, true);
        HistoryDTO dto = TestFixtures.historyDto(
                TestFixtures.SECONDARY_ID, "Mario", TestFixtures.DEFAULT_POINTS, true);

        when(historyRepository.findByPlayer_Id(TestFixtures.SECONDARY_ID)).thenReturn(List.of(entity));
        when(historyMapper.toDTO(entity)).thenReturn(dto);

        assertEquals(1, historyService.getPlayerHistoryByPlayerId(TestFixtures.SECONDARY_ID).size());
    }

    @Test
    void updatePlayerHistory_resolvesPlayerAndSavesEntity() {
        PlayerEntity player = TestFixtures.playerEntity(TestFixtures.SECONDARY_ID, "Mario", null, null);
        HistoryEntity saved = TestFixtures.historyEntity(
                TestFixtures.DEFAULT_ID, player, TestFixtures.DEFAULT_POINTS, true);
        HistoryDTO dto = TestFixtures.historyDto(
                TestFixtures.SECONDARY_ID, "Mario", TestFixtures.DEFAULT_POINTS, true);

        when(playerRepository.findById(TestFixtures.SECONDARY_ID)).thenReturn(Optional.of(player));
        when(historyRepository.save(any(HistoryEntity.class))).thenReturn(saved);

        historyService.updatePlayerHistory(dto);

        verify(historyRepository).save(any(HistoryEntity.class));
    }

    @Test
    void deleteHistoryById_adjustsRankingAndThrowsWhenMissing() {
        PlayerEntity player = TestFixtures.playerEntity(TestFixtures.SECONDARY_ID, "Mario", null, null);
        HistoryEntity entity = TestFixtures.historyEntity(
                TestFixtures.DEFAULT_ID, player, TestFixtures.DEFAULT_POINTS, true);

        when(historyRepository.findById(TestFixtures.DEFAULT_ID)).thenReturn(Optional.of(entity));

        historyService.deleteHistoryById((int) TestFixtures.DEFAULT_ID);

        verify(rankingService).adjustPoints(
                TestFixtures.SECONDARY_ID, -TestFixtures.DEFAULT_POINTS, VICTORY_DELTA);
        verify(historyRepository).deleteById(TestFixtures.DEFAULT_ID);

        when(historyRepository.findById(TestFixtures.MISSING_ID)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class,
                () -> historyService.deleteHistoryById((int) TestFixtures.MISSING_ID));
    }

    @Test
    void deleteHistoryByPlayer_and_deleteAllHistory_delegateToRepository() {
        PlayerEntity player = TestFixtures.playerEntity(TestFixtures.SECONDARY_ID, "Mario", null, null);

        historyService.deleteHistoryByPlayer(player);
        verify(historyRepository).deleteByPlayer(player);

        historyService.deleteAllHistory();
        verify(historyRepository).deleteAll();
    }
}

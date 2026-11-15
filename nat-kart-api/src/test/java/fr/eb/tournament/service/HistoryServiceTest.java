package fr.eb.tournament.service;

import fr.eb.tournament.dto.HistoryDTO;
import fr.eb.tournament.entity.HistoryEntity;
import fr.eb.tournament.mapper.HistoryMapper;
import fr.eb.tournament.repository.HistoryRepository;
import fr.eb.tournament.repository.PlayerRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class HistoryServiceTest {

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
    void getPlayerHistoryMapsAllEntities() {
        HistoryEntity entity = new HistoryEntity();
        HistoryDTO dto = new HistoryDTO();
        when(historyRepository.findAll()).thenReturn(List.of(entity));
        when(historyMapper.toDTO(entity)).thenReturn(dto);

        List<HistoryDTO> result = historyService.getPlayerHistory();

        assertEquals(1, result.size());
        verify(historyRepository).findAll();
    }

    @Test
    void getPlayerHistoryByPlayerNameReturnsEmptyOnBlank() {
        List<HistoryDTO> result = historyService.getPlayerHistoryByPlayerName("   ");
        assertTrue(result.isEmpty());
        verifyNoInteractions(historyRepository);
    }
}

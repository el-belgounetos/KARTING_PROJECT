package fr.eb.tournament.service;

import fr.eb.tournament.dto.ConsoleDTO;
import fr.eb.tournament.dto.CupsDTO;
import fr.eb.tournament.dto.HistoryDTO;
import fr.eb.tournament.dto.RankingDTO;
import fr.eb.tournament.entity.HistoryEntity;
import fr.eb.tournament.entity.PlayerEntity;
import fr.eb.tournament.exception.ResourceNotFoundException;
import fr.eb.tournament.mapper.HistoryMapper;
import fr.eb.tournament.repository.HistoryRepository;
import fr.eb.tournament.repository.PlayerRepository;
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

    @Test
    void getByNameAndId_update_and_deleteOperations() {
        HistoryEntity entity = new HistoryEntity();
        entity.setId(1L);
        entity.setPoints(15);
        entity.setVictory(true);
        PlayerEntity player = new PlayerEntity();
        player.setId(5L);
        player.setName("Mario");
        entity.setPlayer(player);

        HistoryDTO dto = new HistoryDTO();
        RankingDTO playerDto = new RankingDTO();
        playerDto.setPlayerId(5L);
        playerDto.setName("Mario");
        dto.setPlayer(playerDto);
        dto.setPoints(15);
        dto.setVictory(true);
        ConsoleDTO consoleDto = new ConsoleDTO();
        consoleDto.setName("SNES");
        consoleDto.setPicture("snes.png");
        dto.setConsole(consoleDto);
        CupsDTO cupsDto = new CupsDTO();
        cupsDto.setName("Mushroom");
        cupsDto.setPicture("mushroom.png");
        dto.setCups(cupsDto);

        when(historyRepository.findByPlayer_NameContainingIgnoreCase("Mario")).thenReturn(List.of(entity));
        when(historyMapper.toDTO(entity)).thenReturn(dto);
        assertEquals(1, historyService.getPlayerHistoryByPlayerName("Mario").size());

        assertTrue(historyService.getPlayerHistoryByPlayerId(null).isEmpty());
        when(historyRepository.findByPlayer_Id(5L)).thenReturn(List.of(entity));
        assertEquals(1, historyService.getPlayerHistoryByPlayerId(5L).size());

        when(playerRepository.findById(5L)).thenReturn(Optional.of(player));
        when(historyRepository.save(any(HistoryEntity.class))).thenReturn(entity);
        historyService.updatePlayerHistory(dto);
        verify(historyRepository).save(any(HistoryEntity.class));

        when(historyRepository.findById(1L)).thenReturn(Optional.of(entity));
        historyService.deleteHistoryById(1);
        verify(rankingService).adjustPoints(5L, -15, -1);
        verify(historyRepository).deleteById(1L);

        when(historyRepository.findById(99L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> historyService.deleteHistoryById(99));

        historyService.deleteHistoryByPlayer(player);
        verify(historyRepository).deleteByPlayer(player);

        historyService.deleteAllHistory();
        verify(historyRepository).deleteAll();
    }
}

package fr.eb.tournament.service;

import fr.eb.tournament.entity.PlayerEntity;
import fr.eb.tournament.entity.RankingEntity;
import fr.eb.tournament.event.RankingUpdatedEvent;
import fr.eb.tournament.exception.ResourceNotFoundException;
import fr.eb.tournament.mapper.RankingMapper;
import fr.eb.tournament.repository.HistoryRepository;
import fr.eb.tournament.repository.PlayerRepository;
import fr.eb.tournament.repository.RankingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RankingServiceTest {

    @Mock
    private RankingRepository rankingRepository;
    @Mock
    private PlayerRepository playerRepository;
    @Mock
    private HistoryRepository historyRepository;
    @Mock
    private RankingMapper rankingMapper;
    @Mock
    private ApplicationEventPublisher eventPublisher;

    private RankingService rankingService;

    @BeforeEach
    void setUp() {
        rankingService = new RankingService(
                rankingRepository,
                playerRepository,
                historyRepository,
                rankingMapper,
                eventPublisher);
    }

    @Test
    void addPointsToPlayerIncrementsPointsAndVictoriesAndReranks() {
        PlayerEntity player = new PlayerEntity();
        player.setId(1L);
        player.setPseudo("Mario");

        RankingEntity existing = new RankingEntity();
        existing.setPlayer(player);
        existing.setPoints(10);
        existing.setVictory(1);

        when(playerRepository.findById(1L)).thenReturn(Optional.of(player));
        when(rankingRepository.findByPlayer(player)).thenReturn(Optional.of(existing));
        when(rankingRepository.findAllByOrderByPointsDesc()).thenReturn(List.of(existing));

        rankingService.addPointsToPlayer(1L, 15, true);

        assertEquals(25, existing.getPoints());
        assertEquals(2, existing.getVictory());
        assertEquals(1, existing.getRank());
        verify(rankingRepository).save(existing);
        verify(rankingRepository).saveAll(List.of(existing));
        verify(eventPublisher).publishEvent(any(RankingUpdatedEvent.class));
    }

    @Test
    void adjustPointsAppliesDeltasAndPublishesEvent() {
        PlayerEntity player = new PlayerEntity();
        player.setId(2L);
        player.setPseudo("Luigi");

        RankingEntity ranking = new RankingEntity();
        ranking.setPlayer(player);
        ranking.setPoints(30);
        ranking.setVictory(2);

        when(playerRepository.findById(2L)).thenReturn(Optional.of(player));
        when(rankingRepository.findByPlayer(player)).thenReturn(Optional.of(ranking));
        when(rankingRepository.findAllByOrderByPointsDesc()).thenReturn(List.of(ranking));

        rankingService.adjustPoints(2L, -10, -1);

        assertEquals(20, ranking.getPoints());
        assertEquals(1, ranking.getVictory());
        verify(eventPublisher).publishEvent(any(RankingUpdatedEvent.class));
    }

    @Test
    void updatePointsThrowsWhenPlayerMissing() {
        when(playerRepository.findById(99L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> rankingService.updatePointsByPlayerId(99L, 10, 1));
    }
}

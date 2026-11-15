package fr.eb.tournament.service;

import fr.eb.tournament.dto.PlayerDTO;
import fr.eb.tournament.dto.PlayerStatsDTO;
import fr.eb.tournament.dto.TournamentConfigDTO;
import fr.eb.tournament.entity.PlayerEntity;
import fr.eb.tournament.entity.TeamEntity;
import fr.eb.tournament.mapper.PlayerMapper;
import fr.eb.tournament.repository.PlayerRepository;
import fr.eb.tournament.repository.TeamRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PlayerServiceTest {

    private static final long PLAYER_ID = 10L;
    private static final long TEAM_ID = 5L;
    private static final long TOTAL_PLAYERS = 8L;
    private static final long WITH_AVATAR = 5L;

    @Mock
    private CharacterService characterService;
    @Mock
    private RankingService rankingService;
    @Mock
    private HistoryService historyService;
    @Mock
    private PlayerRepository playerRepository;
    @Mock
    private PlayerMapper playerMapper;
    @Mock
    private TournamentConfigService tournamentConfigService;
    @Mock
    private TeamRepository teamRepository;

    private PlayerService playerService;

    @BeforeEach
    void setUp() {
        playerService = new PlayerService(
                characterService,
                rankingService,
                historyService,
                playerRepository,
                playerMapper,
                tournamentConfigService);
        ReflectionTestUtils.setField(playerService, "teamRepository", teamRepository);
    }

    @Test
    void getAllPlayers_mapsEntities() {
        PlayerEntity entity = new PlayerEntity();
        PlayerDTO dto = new PlayerDTO();
        dto.setPseudo("Mario");
        when(playerRepository.findAll()).thenReturn(List.of(entity));
        when(playerMapper.toDTO(entity)).thenReturn(dto);

        assertThat(playerService.getAllPlayers()).containsExactly(dto);
    }

    @Test
    void createPlayer_skipsDuplicateAndCreatesNewWithTeamAndAvatarPoolRemoval() {
        PlayerDTO dup = new PlayerDTO();
        dup.setPseudo("Existing");
        when(playerRepository.existsByPseudoIgnoreCase("Existing")).thenReturn(true);

        playerService.createPlayer(dup);
        verify(playerRepository, never()).save(any());

        PlayerDTO input = new PlayerDTO();
        input.setId(PLAYER_ID);
        input.setPseudo("Luigi");
        input.setPicture("luigi.png");
        input.setTeamId(TEAM_ID);

        PlayerEntity mapped = new PlayerEntity();
        TeamEntity team = new TeamEntity();
        team.setId(TEAM_ID);
        PlayerEntity saved = new PlayerEntity();
        saved.setId(PLAYER_ID);

        when(playerRepository.existsByPseudoIgnoreCase("Luigi")).thenReturn(false);
        when(playerMapper.toEntity(input)).thenReturn(mapped);
        when(teamRepository.findById(TEAM_ID)).thenReturn(Optional.of(team));
        when(playerRepository.save(mapped)).thenReturn(saved);
        when(tournamentConfigService.getConfig()).thenReturn(new TournamentConfigDTO(1L, false, false));

        playerService.createPlayer(input);

        assertThat(mapped.getTeam()).isSameAs(team);
        assertThat(input.getId()).isEqualTo(PLAYER_ID);
        verify(characterService).removeCaracter("luigi");
        verify(rankingService).createRankingEntry(PLAYER_ID);
    }

    @Test
    void updatePlayer_handlesNullIdAndPictureSwapAndTeamRemoval() {
        PlayerDTO nullId = new PlayerDTO();
        playerService.updatePlayer(nullId);
        verify(playerRepository, never()).findById(any());

        PlayerEntity existing = new PlayerEntity();
        existing.setId(PLAYER_ID);
        existing.setName("Old");
        existing.setPicture("mario.png");

        PlayerDTO update = new PlayerDTO();
        update.setId(PLAYER_ID);
        update.setName("New");
        update.setFirstname("F");
        update.setPseudo("P");
        update.setAge(25);
        update.setEmail("a@b.c");
        update.setCategory("Pro");
        update.setPicture("peach.png");
        update.setTeamId(null);

        when(playerRepository.findById(PLAYER_ID)).thenReturn(Optional.of(existing));
        when(tournamentConfigService.getConfig()).thenReturn(new TournamentConfigDTO(1L, false, true));

        playerService.updatePlayer(update);

        verify(characterService).introduceCaracter("mario");
        verify(characterService).removeCaracter("peach");
        assertThat(existing.getTeam()).isNull();
        assertThat(existing.getPicture()).isEqualTo("peach.png");
        verify(playerRepository).save(existing);
    }

    @Test
    void deletePlayer_handlesFoundAndMissingAndRankingError() {
        PlayerEntity existing = new PlayerEntity();
        existing.setPseudo("Toad");
        existing.setPicture("toad.png");
        when(playerRepository.findByPseudo("Toad")).thenReturn(Optional.of(existing));
        when(tournamentConfigService.getConfig()).thenReturn(new TournamentConfigDTO(1L, false, true));
        doThrow(new RuntimeException("no rank")).when(rankingService).deleteRankingEntry("Toad");

        playerService.deletePlayer("Toad");

        verify(characterService).introduceCaracter("toad");
        verify(historyService).deleteHistoryByPlayer(existing);
        verify(playerRepository).delete(existing);

        when(playerRepository.findByPseudo("Ghost")).thenReturn(Optional.empty());
        playerService.deletePlayer("Ghost");
        verify(rankingService).deleteRankingEntry("Ghost");
    }

    @Test
    void deleteAllPlayers_generatePlayers_removePicture_and_getStats() {
        playerService.deleteAllPlayers();
        verify(rankingService).clearRanking();
        verify(historyService).deleteAllHistory();
        verify(playerRepository).deleteAll();
        verify(characterService).resetExcludeList();

        when(characterService.getAllCaracters()).thenReturn(List.of("yoshi.png"));
        when(playerRepository.existsByPseudoIgnoreCase(any())).thenReturn(false);
        PlayerEntity mapped = new PlayerEntity();
        PlayerEntity saved = new PlayerEntity();
        saved.setId(PLAYER_ID);
        when(playerMapper.toEntity(any())).thenReturn(mapped);
        when(playerRepository.save(any())).thenReturn(saved);
        when(tournamentConfigService.getConfig()).thenReturn(new TournamentConfigDTO(1L, true, true));

        playerService.generatePlayers(2, true);
        verify(playerRepository, org.mockito.Mockito.times(2)).save(any());

        playerService.removePictureFromPlayers("yoshi");
        verify(playerRepository).removePictureFromAll("yoshi", "yoshi.png");

        when(playerRepository.count()).thenReturn(TOTAL_PLAYERS);
        when(playerRepository.countByPictureIsNotNullAndPictureNot("")).thenReturn(WITH_AVATAR);

        PlayerStatsDTO stats = playerService.getPlayerStats();
        assertThat(stats.getTotalPlayers()).isEqualTo(TOTAL_PLAYERS);
        assertThat(stats.getPlayersWithAvatar()).isEqualTo(WITH_AVATAR);
        assertThat(stats.getPlayersWithoutAvatar()).isEqualTo(TOTAL_PLAYERS - WITH_AVATAR);
    }
}

package fr.eb.tournament.service;

import fr.eb.tournament.dto.PlayerDTO;
import fr.eb.tournament.dto.PlayerStatsDTO;
import fr.eb.tournament.entity.PlayerEntity;
import fr.eb.tournament.entity.TeamEntity;
import fr.eb.tournament.exception.ConflictException;
import fr.eb.tournament.exception.ResourceNotFoundException;
import fr.eb.tournament.mapper.PlayerMapper;
import fr.eb.tournament.repository.PlayerRepository;
import fr.eb.tournament.repository.TeamRepository;
import fr.eb.tournament.support.TestFixtures;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PlayerServiceTest {

    private static final long PLAYER_ID = 10L;
    private static final long TOTAL_PLAYERS = 8L;
    private static final long WITH_AVATAR = 5L;
    private static final int GENERATED_PLAYER_COUNT = 2;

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
        PlayerEntity entity = TestFixtures.playerEntity(PLAYER_ID, "Mario", "mario.png", null);
        PlayerDTO dto = TestFixtures.playerDto(PLAYER_ID, "Mario", "mario.png", null);
        when(playerRepository.findAll()).thenReturn(List.of(entity));
        when(playerMapper.toDTO(entity)).thenReturn(dto);

        assertThat(playerService.getAllPlayers()).containsExactly(dto);
    }

    @Test
    void createPlayer_reportsDuplicateAndCreatesNewWithTeamAndAvatarPoolRemoval() {
        PlayerDTO dup = TestFixtures.playerDto(null, "Existing", null, null);
        when(playerRepository.existsByPseudoIgnoreCase("Existing")).thenReturn(true);

        assertThatThrownBy(() -> playerService.createPlayer(dup))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("Existing");
        verify(playerRepository, never()).save(any());

        PlayerDTO input = TestFixtures.playerDto(PLAYER_ID, "Luigi", "luigi.png", TestFixtures.SECONDARY_ID);
        PlayerEntity mapped = new PlayerEntity();
        TeamEntity team = TestFixtures.teamEntity(TestFixtures.SECONDARY_ID, "Red", null);
        PlayerEntity saved = TestFixtures.playerEntity(PLAYER_ID, "Luigi", "luigi.png", team);

        when(playerRepository.existsByPseudoIgnoreCase("Luigi")).thenReturn(false);
        when(playerMapper.toEntity(input)).thenReturn(mapped);
        when(teamRepository.findById(TestFixtures.SECONDARY_ID)).thenReturn(Optional.of(team));
        when(playerRepository.save(mapped)).thenReturn(saved);
        when(tournamentConfigService.getConfig()).thenReturn(TestFixtures.configDto(false, false));

        playerService.createPlayer(input);

        assertThat(mapped.getTeam()).isSameAs(team);
        assertThat(input.getId()).isEqualTo(PLAYER_ID);
        verify(characterService).removeCaracter("luigi");
        verify(rankingService).createRankingEntry(PLAYER_ID);
    }

    @Test
    void updatePlayer_reportsUnknownPlayerAndTakenPseudo() {
        PlayerDTO update = TestFixtures.playerDto(PLAYER_ID, "Taken", null, null);
        when(playerRepository.findById(PLAYER_ID)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> playerService.updatePlayer(update)).isInstanceOf(ResourceNotFoundException.class);

        when(playerRepository.findById(PLAYER_ID))
                .thenReturn(Optional.of(TestFixtures.playerEntity(PLAYER_ID, "Old", null, null)));
        when(playerRepository.existsByPseudoIgnoreCase("Taken")).thenReturn(true);
        assertThatThrownBy(() -> playerService.updatePlayer(update)).isInstanceOf(ConflictException.class);

        verify(playerRepository, never()).save(any());
    }

    @Test
    void updatePlayer_handlesNullIdAndPictureSwapAndTeamRemoval() {
        assertThatThrownBy(() -> playerService.updatePlayer(new PlayerDTO()))
                .isInstanceOf(IllegalArgumentException.class);
        verify(playerRepository, never()).findById(any());

        PlayerEntity existing = TestFixtures.playerEntity(PLAYER_ID, "Old", "mario.png", null);
        PlayerDTO update = TestFixtures.playerDto(PLAYER_ID, "New", "peach.png", null);

        when(playerRepository.findById(PLAYER_ID)).thenReturn(Optional.of(existing));
        when(tournamentConfigService.getConfig()).thenReturn(TestFixtures.configDto(false, true));

        playerService.updatePlayer(update);

        verify(characterService).introduceCaracter("mario");
        verify(characterService).removeCaracter("peach");
        assertThat(existing.getTeam()).isNull();
        assertThat(existing.getPicture()).isEqualTo("peach.png");
        verify(playerRepository).save(existing);
    }

    @Test
    void deletePlayer_handlesFoundAndMissingAndRankingError() {
        PlayerEntity existing = TestFixtures.playerEntity(PLAYER_ID, "Toad", "toad.png", null);
        when(playerRepository.findByPseudo("Toad")).thenReturn(Optional.of(existing));
        when(tournamentConfigService.getConfig()).thenReturn(TestFixtures.configDto(false, true));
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
    void deleteAllPlayers_clearsDependentTablesAndResetsPool() {
        playerService.deleteAllPlayers();

        verify(rankingService).clearRanking();
        verify(historyService).deleteAllHistory();
        verify(playerRepository).deleteAll();
        verify(characterService).resetExcludeList();
    }

    @Test
    void generatePlayers_assignsAvailableAvatarsAndSavesAll() {
        PlayerEntity mapped = new PlayerEntity();
        PlayerEntity saved = TestFixtures.playerEntity(PLAYER_ID, "Gen", "yoshi.png", null);

        when(characterService.getAllCaracters()).thenReturn(List.of("yoshi.png"));
        when(playerRepository.existsByPseudoIgnoreCase(any())).thenReturn(false);
        when(playerMapper.toEntity(any())).thenReturn(mapped);
        when(playerRepository.save(any())).thenReturn(saved);
        when(tournamentConfigService.getConfig()).thenReturn(TestFixtures.configDto(true, true));

        playerService.generatePlayers(GENERATED_PLAYER_COUNT, true);

        verify(playerRepository, org.mockito.Mockito.times(GENERATED_PLAYER_COUNT)).save(any());
    }

    @Test
    void removePictureFromPlayers_and_getPlayerStats() {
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

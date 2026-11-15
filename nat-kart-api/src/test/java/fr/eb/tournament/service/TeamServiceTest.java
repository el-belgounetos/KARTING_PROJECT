package fr.eb.tournament.service;

import fr.eb.tournament.dto.PlayerDTO;
import fr.eb.tournament.dto.TeamDTO;
import fr.eb.tournament.dto.TeamStatsDTO;
import fr.eb.tournament.entity.PlayerEntity;
import fr.eb.tournament.entity.TeamEntity;
import fr.eb.tournament.exception.ResourceNotFoundException;
import fr.eb.tournament.mapper.PlayerMapper;
import fr.eb.tournament.mapper.TeamMapper;
import fr.eb.tournament.repository.PlayerRepository;
import fr.eb.tournament.repository.TeamRepository;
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
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TeamServiceTest {

    private static final long TEAM_PLAYER_COUNT = 2L;
    private static final long TOTAL_TEAMS = 4L;
    private static final long TEAMS_WITH_LOGO = 3L;
    private static final int GENERATED_TEAM_COUNT = 2;
    private static final int INVALID_TEAM_COUNT = 0;

    @Mock
    private TeamRepository teamRepository;
    @Mock
    private PlayerRepository playerRepository;
    @Mock
    private TeamMapper teamMapper;
    @Mock
    private PlayerMapper playerMapper;
    @Mock
    private TeamLogoService teamLogoService;
    @Mock
    private TournamentConfigService tournamentConfigService;

    private TeamService teamService;

    @BeforeEach
    void setUp() {
        teamService = new TeamService(
                teamRepository,
                playerRepository,
                teamMapper,
                playerMapper,
                teamLogoService,
                tournamentConfigService);
    }

    @Test
    void createTeam_rejectsDuplicateName() {
        TeamDTO dto = TestFixtures.teamDto(null, "RedShell", null);
        when(teamRepository.existsByName("RedShell")).thenReturn(true);

        assertThrows(IllegalArgumentException.class, () -> teamService.createTeam(dto));
    }

    @Test
    void createTeam_savesEntityAndConsumesLogoWhenReuseDisabled() {
        TeamDTO input = TestFixtures.teamDto(null, "BlueShell", "blue.png");
        TeamEntity saved = TestFixtures.teamEntity(TestFixtures.DEFAULT_ID, "BlueShell", "blue.png");
        TeamDTO mapped = TestFixtures.teamDto(TestFixtures.DEFAULT_ID, "BlueShell", "blue.png");

        when(teamRepository.existsByName("BlueShell")).thenReturn(false);
        when(teamRepository.save(any(TeamEntity.class))).thenReturn(saved);
        when(tournamentConfigService.getConfig()).thenReturn(TestFixtures.configDto(true, false));
        when(teamMapper.toDTO(saved)).thenReturn(mapped);

        TeamDTO result = teamService.createTeam(input);

        assertEquals("BlueShell", result.getName());
        verify(teamLogoService).removeLogo("blue");
    }

    @Test
    void getAllTeams_includesPlayerCount() {
        TeamEntity team = TestFixtures.teamEntity(TestFixtures.DEFAULT_ID, "Alpha", "alpha.png");
        TeamDTO dto = TestFixtures.teamDto(TestFixtures.DEFAULT_ID, "Alpha", "alpha.png");

        when(teamRepository.findAll()).thenReturn(List.of(team));
        when(teamMapper.toDTO(team)).thenReturn(dto);
        when(playerRepository.countByTeamId(TestFixtures.DEFAULT_ID)).thenReturn(TEAM_PLAYER_COUNT);

        List<TeamDTO> all = teamService.getAllTeams();

        assertEquals(1, all.size());
        assertEquals(TEAM_PLAYER_COUNT, all.get(0).getPlayerCount());
    }

    @Test
    void updateTeam_swapsLogoInPoolWhenReuseDisabled() {
        TeamEntity team = TestFixtures.teamEntity(TestFixtures.DEFAULT_ID, "Alpha", "alpha.png");
        TeamDTO updateInput = TestFixtures.teamDto(TestFixtures.DEFAULT_ID, "Alpha Prime", "prime.png");
        TeamDTO mapped = TestFixtures.teamDto(TestFixtures.DEFAULT_ID, "Alpha Prime", "prime.png");

        when(teamRepository.findById(TestFixtures.DEFAULT_ID)).thenReturn(Optional.of(team));
        when(teamRepository.findByName("Alpha Prime")).thenReturn(Optional.empty());
        when(tournamentConfigService.getConfig()).thenReturn(TestFixtures.configDto(true, false));
        when(teamRepository.save(team)).thenReturn(team);
        when(teamMapper.toDTO(team)).thenReturn(mapped);

        Optional<TeamDTO> updated = teamService.updateTeam(TestFixtures.DEFAULT_ID, updateInput);

        assertTrue(updated.isPresent());
        verify(teamLogoService).introduceLogo("alpha");
        verify(teamLogoService).removeLogo("prime");
    }

    @Test
    void deleteTeam_blocksWhenPlayersAssigned() {
        TeamEntity team = TestFixtures.teamEntity(TestFixtures.DEFAULT_ID, "Alpha", "alpha.png");
        PlayerEntity member = TestFixtures.playerEntity(TestFixtures.DEFAULT_ID, "Mario", null, team);

        when(teamRepository.findById(TestFixtures.DEFAULT_ID)).thenReturn(Optional.of(team));
        when(playerRepository.findByTeamId(TestFixtures.DEFAULT_ID)).thenReturn(List.of(member));

        assertThrows(IllegalStateException.class, () -> teamService.deleteTeam(TestFixtures.DEFAULT_ID));
    }

    @Test
    void deleteTeam_releasesLogoAndDeletesWhenEmpty() {
        TeamEntity team = TestFixtures.teamEntity(TestFixtures.DEFAULT_ID, "Alpha", "prime.png");

        when(teamRepository.findById(TestFixtures.DEFAULT_ID)).thenReturn(Optional.of(team));
        when(playerRepository.findByTeamId(TestFixtures.DEFAULT_ID)).thenReturn(List.of());
        when(tournamentConfigService.getConfig()).thenReturn(TestFixtures.configDto(true, false));

        teamService.deleteTeam(TestFixtures.DEFAULT_ID);

        verify(teamLogoService).introduceLogo("prime");
        verify(teamRepository).delete(team);
    }

    @Test
    void getPlayersByTeamId_handlesFoundAndMissingTeam() {
        when(teamRepository.existsById(TestFixtures.MISSING_ID)).thenReturn(false);
        assertThrows(ResourceNotFoundException.class, () -> teamService.getPlayersByTeamId(TestFixtures.MISSING_ID));

        TeamEntity team = TestFixtures.teamEntity(TestFixtures.DEFAULT_ID, "Alpha", null);
        PlayerEntity member = TestFixtures.playerEntity(TestFixtures.DEFAULT_ID, "Mario", null, team);

        when(teamRepository.existsById(TestFixtures.DEFAULT_ID)).thenReturn(true);
        when(playerRepository.findByTeamId(TestFixtures.DEFAULT_ID)).thenReturn(List.of(member));
        when(playerMapper.toDTO(member)).thenReturn(new PlayerDTO());

        assertEquals(1, teamService.getPlayersByTeamId(TestFixtures.DEFAULT_ID).size());
    }

    @Test
    void findOrCreateByName_getTeamById_and_removeLogoFromTeams() {
        TeamEntity team = TestFixtures.teamEntity(TestFixtures.DEFAULT_ID, "Alpha", null);
        when(teamRepository.findById(TestFixtures.DEFAULT_ID)).thenReturn(Optional.of(team));
        when(teamMapper.toDTO(team)).thenReturn(TestFixtures.teamDto(TestFixtures.DEFAULT_ID, "Alpha", null));
        assertTrue(teamService.getTeamById(TestFixtures.DEFAULT_ID).isPresent());

        when(teamRepository.findByName("NewTeam")).thenReturn(Optional.empty());
        when(teamRepository.save(any(TeamEntity.class))).thenReturn(team);
        assertEquals(team, teamService.findOrCreateByName("NewTeam"));

        teamService.removeLogoFromTeams("prime");
        verify(teamRepository).removeLogoFromAll("prime", "prime.png");
    }

    @Test
    void generateTeams_validatesCountAndAssignsLogos() {
        assertThrows(IllegalArgumentException.class, () -> teamService.generateTeams(INVALID_TEAM_COUNT, false));

        when(teamLogoService.getAvailableLogos()).thenReturn(List.of("l1.png"));
        when(teamRepository.existsByName(any())).thenReturn(false);
        when(tournamentConfigService.getConfig()).thenReturn(TestFixtures.configDto(true, false));

        teamService.generateTeams(GENERATED_TEAM_COUNT, true);

        verify(teamLogoService).removeLogo("l1");
        verify(teamRepository, org.mockito.Mockito.times(GENERATED_TEAM_COUNT)).save(any(TeamEntity.class));
    }

    @Test
    void deleteAllTeams_and_getTeamStats() {
        TeamEntity team = TestFixtures.teamEntity(TestFixtures.DEFAULT_ID, "Alpha", "alpha.png");
        when(playerRepository.findByTeamId(TestFixtures.DEFAULT_ID)).thenReturn(List.of());
        when(teamRepository.findAll()).thenReturn(List.of(team));
        when(tournamentConfigService.getConfig()).thenReturn(TestFixtures.configDto(true, false));

        teamService.deleteAllTeams();
        verify(teamLogoService).introduceLogo("alpha");
        verify(teamRepository).deleteAll();

        when(teamRepository.count()).thenReturn(TOTAL_TEAMS);
        when(teamRepository.countByLogoIsNotNullAndLogoNot("")).thenReturn(TEAMS_WITH_LOGO);
        TeamStatsDTO stats = teamService.getTeamStats();
        assertEquals(TOTAL_TEAMS, stats.getTotalTeams());
        assertEquals(TEAMS_WITH_LOGO, stats.getTeamsWithLogo());
        assertEquals(TOTAL_TEAMS - TEAMS_WITH_LOGO, stats.getTeamsWithoutLogo());
    }
}

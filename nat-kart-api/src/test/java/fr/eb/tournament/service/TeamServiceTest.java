package fr.eb.tournament.service;

import fr.eb.tournament.dto.PlayerDTO;
import fr.eb.tournament.dto.TeamDTO;
import fr.eb.tournament.dto.TeamStatsDTO;
import fr.eb.tournament.dto.TournamentConfigDTO;
import fr.eb.tournament.entity.PlayerEntity;
import fr.eb.tournament.entity.TeamEntity;
import fr.eb.tournament.exception.ResourceNotFoundException;
import fr.eb.tournament.mapper.PlayerMapper;
import fr.eb.tournament.mapper.TeamMapper;
import fr.eb.tournament.repository.PlayerRepository;
import fr.eb.tournament.repository.TeamRepository;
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
    void createTeamRejectsDuplicateName() {
        TeamDTO dto = new TeamDTO();
        dto.setName("RedShell");
        when(teamRepository.existsByName("RedShell")).thenReturn(true);

        assertThrows(IllegalArgumentException.class, () -> teamService.createTeam(dto));
    }

    @Test
    void createTeamSavesEntityAndConsumesLogoWhenReuseDisabled() {
        TeamDTO input = new TeamDTO();
        input.setName("BlueShell");
        input.setLogo("blue.png");

        TeamEntity saved = new TeamEntity();
        saved.setId(1L);
        saved.setName("BlueShell");
        saved.setLogo("blue.png");

        TeamDTO mapped = new TeamDTO();
        mapped.setId(1L);
        mapped.setName("BlueShell");

        TournamentConfigDTO config = new TournamentConfigDTO();
        config.setAllowTeamLogoReuse(false);

        when(teamRepository.existsByName("BlueShell")).thenReturn(false);
        when(teamRepository.save(any(TeamEntity.class))).thenReturn(saved);
        when(tournamentConfigService.getConfig()).thenReturn(config);
        when(teamMapper.toDTO(saved)).thenReturn(mapped);

        TeamDTO result = teamService.createTeam(input);

        assertEquals("BlueShell", result.getName());
        verify(teamLogoService).removeLogo("blue");
    }

    @Test
    void getAllTeams_updateTeam_deleteTeam_and_stats() {
        TeamEntity team = new TeamEntity();
        team.setId(1L);
        team.setName("Alpha");
        team.setLogo("alpha.png");

        TeamDTO dto = new TeamDTO();
        dto.setId(1L);
        dto.setName("Alpha");

        when(teamRepository.findAll()).thenReturn(List.of(team));
        when(teamMapper.toDTO(team)).thenReturn(dto);
        when(playerRepository.countByTeamId(1L)).thenReturn(2L);

        List<TeamDTO> all = teamService.getAllTeams();
        assertEquals(1, all.size());
        assertEquals(2L, all.get(0).getPlayerCount());

        TeamDTO updateInput = new TeamDTO();
        updateInput.setName("Alpha Prime");
        updateInput.setLogo("prime.png");

        when(teamRepository.findById(1L)).thenReturn(Optional.of(team));
        when(teamRepository.findByName("Alpha Prime")).thenReturn(Optional.empty());
        TournamentConfigDTO config = new TournamentConfigDTO(1L, true, false);
        when(tournamentConfigService.getConfig()).thenReturn(config);
        when(teamRepository.save(team)).thenReturn(team);

        Optional<TeamDTO> updated = teamService.updateTeam(1L, updateInput);
        assertTrue(updated.isPresent());
        verify(teamLogoService).introduceLogo("alpha");
        verify(teamLogoService).removeLogo("prime");

        PlayerEntity member = new PlayerEntity();
        member.setPseudo("Mario");
        when(playerRepository.findByTeamId(1L)).thenReturn(List.of(member));
        assertThrows(IllegalStateException.class, () -> teamService.deleteTeam(1L));

        when(playerRepository.findByTeamId(1L)).thenReturn(List.of());
        teamService.deleteTeam(1L);
        verify(teamLogoService).introduceLogo("prime");
        verify(teamRepository).delete(team);

        when(teamRepository.existsById(99L)).thenReturn(false);
        assertThrows(ResourceNotFoundException.class, () -> teamService.getPlayersByTeamId(99L));

        when(teamRepository.existsById(1L)).thenReturn(true);
        when(playerRepository.findByTeamId(1L)).thenReturn(List.of(member));
        when(playerMapper.toDTO(member)).thenReturn(new PlayerDTO());
        assertEquals(1, teamService.getPlayersByTeamId(1L).size());

        when(teamRepository.findById(1L)).thenReturn(Optional.of(team));
        assertTrue(teamService.getTeamById(1L).isPresent());

        when(teamRepository.findByName("NewTeam")).thenReturn(Optional.empty());
        when(teamRepository.save(any(TeamEntity.class))).thenReturn(team);
        assertEquals(team, teamService.findOrCreateByName("NewTeam"));

        teamService.removeLogoFromTeams("prime");
        verify(teamRepository).removeLogoFromAll("prime", "prime.png");

        assertThrows(IllegalArgumentException.class, () -> teamService.generateTeams(0, false));
        when(teamLogoService.getAvailableLogos()).thenReturn(List.of("l1.png"));
        when(teamRepository.existsByName(any())).thenReturn(false);
        teamService.generateTeams(2, true);

        when(playerRepository.findByTeamId(1L)).thenReturn(List.of());
        when(teamRepository.findAll()).thenReturn(List.of(team));
        teamService.deleteAllTeams();
        verify(teamRepository).deleteAll();

        when(teamRepository.count()).thenReturn(4L);
        when(teamRepository.countByLogoIsNotNullAndLogoNot("")).thenReturn(3L);
        TeamStatsDTO stats = teamService.getTeamStats();
        assertEquals(4L, stats.getTotalTeams());
        assertEquals(3L, stats.getTeamsWithLogo());
        assertEquals(1L, stats.getTeamsWithoutLogo());
    }
}

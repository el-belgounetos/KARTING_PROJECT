package fr.eb.tournament.service;

import fr.eb.tournament.dto.TeamDTO;
import fr.eb.tournament.dto.TournamentConfigDTO;
import fr.eb.tournament.entity.TeamEntity;
import fr.eb.tournament.mapper.PlayerMapper;
import fr.eb.tournament.mapper.TeamMapper;
import fr.eb.tournament.repository.PlayerRepository;
import fr.eb.tournament.repository.TeamRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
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
}

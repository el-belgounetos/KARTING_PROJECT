package fr.eb.tournament.service;

import fr.eb.tournament.dto.TournamentConfigDTO;
import fr.eb.tournament.entity.TournamentConfig;
import fr.eb.tournament.mapper.TournamentConfigMapper;
import fr.eb.tournament.repository.TournamentConfigRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TournamentConfigServiceTest {

    @Mock
    private TournamentConfigRepository repository;
    @Mock
    private TournamentConfigMapper mapper;
    @Mock
    private CharacterService characterService;
    @Mock
    private TeamLogoService teamLogoService;

    private TournamentConfigService service;

    @BeforeEach
    void setUp() {
        service = new TournamentConfigService(repository, mapper, characterService, teamLogoService);
    }

    @Test
    void getConfig_returnsExistingConfig() {
        TournamentConfig existing = new TournamentConfig(false, true);
        TournamentConfigDTO dto = new TournamentConfigDTO(1L, false, true);
        when(repository.findAll()).thenReturn(List.of(existing));
        when(mapper.toDTO(existing)).thenReturn(dto);

        TournamentConfigDTO result = service.getConfig();

        assertThat(result).isSameAs(dto);
    }

    @Test
    void getConfig_createsDefaultWhenEmpty() {
        TournamentConfig created = new TournamentConfig(true, true);
        TournamentConfigDTO dto = new TournamentConfigDTO(1L, true, true);
        when(repository.findAll()).thenReturn(List.of());
        when(repository.save(any(TournamentConfig.class))).thenReturn(created);
        when(mapper.toDTO(created)).thenReturn(dto);

        TournamentConfigDTO result = service.getConfig();

        assertThat(result).isSameAs(dto);
        verify(repository).save(any(TournamentConfig.class));
    }

    @Test
    void updateConfig_savesAndRefreshesExclusionServices() {
        TournamentConfig existing = new TournamentConfig(true, true);
        TournamentConfigDTO input = new TournamentConfigDTO(1L, false, false);
        TournamentConfigDTO expected = new TournamentConfigDTO(1L, false, false);

        when(repository.findAll()).thenReturn(List.of(existing));
        when(repository.save(existing)).thenReturn(existing);
        when(mapper.toDTO(existing)).thenReturn(expected);

        TournamentConfigDTO result = service.updateConfig(input);

        assertThat(result).isSameAs(expected);
        assertThat(existing.getAllowPlayerImageReuse()).isFalse();
        assertThat(existing.getAllowTeamLogoReuse()).isFalse();
        verify(characterService).refresh();
        verify(teamLogoService).refresh();
    }

    @Test
    void updateConfig_createsNewEntityWhenNoneExists() {
        TournamentConfigDTO input = new TournamentConfigDTO(null, true, false);
        TournamentConfig saved = new TournamentConfig(true, false);
        TournamentConfigDTO expected = new TournamentConfigDTO(2L, true, false);

        when(repository.findAll()).thenReturn(List.of());
        when(repository.save(any(TournamentConfig.class))).thenReturn(saved);
        when(mapper.toDTO(saved)).thenReturn(expected);

        TournamentConfigDTO result = service.updateConfig(input);

        assertThat(result).isSameAs(expected);
        verify(characterService).refresh();
        verify(teamLogoService).refresh();
    }
}

package fr.eb.tournament.service;

import fr.eb.tournament.repository.PlayerRepository;
import fr.eb.tournament.repository.TeamRepository;
import fr.eb.tournament.support.TestFixtures;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CharacterAndTeamLogoServiceTest {

    @Mock
    private ImageService imageService;
    @Mock
    private PlayerRepository playerRepository;
    @Mock
    private TeamRepository teamRepository;
    @Mock
    private TournamentConfigService tournamentConfigService;

    @Test
    void characterService_managesExclusionsBasedOnConfig() {
        CharacterService service = new CharacterService(imageService, playerRepository, tournamentConfigService);

        when(tournamentConfigService.getConfig()).thenReturn(TestFixtures.configDto(false, false));
        when(playerRepository.findAllAssignedPictures()).thenReturn(List.of("mario.png"));
        service.init();
        assertThat(service.getExcludePool()).containsExactly("mario.png");

        when(imageService.extractPicturesFromFolder(eq("images/players"), anyList()))
                .thenReturn(List.of("luigi.png"));
        assertThat(service.getAllCaracters()).containsExactly("luigi.png");

        service.removeCaracter("luigi.png");
        assertThat(service.getExcludePool()).containsExactly("mario.png", "luigi.png");
        service.introduceCaracter("mario.png");
        assertThat(service.getExcludePool()).containsExactly("luigi.png");

        when(tournamentConfigService.getConfig()).thenReturn(TestFixtures.configDto(true, true));
        service.refresh();
        assertThat(service.getExcludePool()).isEmpty();
    }

    @Test
    void teamLogoService_managesExclusionsBasedOnConfig() {
        TeamLogoService service = new TeamLogoService(imageService, teamRepository, tournamentConfigService);

        when(tournamentConfigService.getConfig()).thenReturn(TestFixtures.configDto(false, false));
        when(teamRepository.findAllAssignedLogos()).thenReturn(List.of("red.png"));
        service.init();
        assertThat(service.getExcludePool()).containsExactly("red.png");

        when(imageService.extractPicturesFromFolder(eq("images/team"), anyList()))
                .thenReturn(List.of("blue.png"));
        assertThat(service.getAllTeamLogos()).containsExactly("blue.png");
        assertThat(service.getAvailableLogos()).containsExactly("blue.png");

        service.removeLogo("blue.png");
        assertThat(service.getExcludePool()).containsExactly("red.png", "blue.png");
        service.introduceLogo("red.png");
        assertThat(service.getExcludePool()).containsExactly("blue.png");

        when(tournamentConfigService.getConfig()).thenReturn(TestFixtures.configDto(true, true));
        service.removeLogo("yellow.png");
        assertThat(service.getExcludePool()).containsExactly("blue.png");

        service.refresh();
        assertThat(service.getExcludePool()).isEmpty();
    }
}

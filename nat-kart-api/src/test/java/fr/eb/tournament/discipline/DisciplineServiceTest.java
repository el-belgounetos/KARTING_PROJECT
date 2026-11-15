package fr.eb.tournament.discipline;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class DisciplineServiceTest {

    private DisciplineService disciplineService;

    @BeforeEach
    void setUp() {
        disciplineService = new DisciplineService();
    }

    @Test
    void defaultActiveDiscipline_isRacing() {
        assertThat(disciplineService.getActiveDiscipline()).isEqualTo(Discipline.RACING);

        DisciplineThemeDTO theme = disciplineService.getActiveTheme();
        assertThat(theme.getDisciplineId()).isEqualTo(Discipline.RACING.name());
        assertThat(theme.getDisplayName()).isEqualTo(Discipline.RACING.getDisplayName());
        assertThat(theme.getRoundLabel()).isEqualTo(Discipline.RACING.getRoundLabel());
        assertThat(theme.getStageLabel()).isEqualTo(Discipline.RACING.getStageLabel());
        assertThat(theme.getParticipantLabel()).isEqualTo(Discipline.RACING.getParticipantLabel());
        assertThat(theme.getMetricLabel()).isEqualTo(Discipline.RACING.getMetricLabel());
        assertThat(theme.getScoreLabel()).isEqualTo(Discipline.RACING.getScoreLabel());
        assertThat(theme.getDefaultIcon()).isEqualTo(Discipline.RACING.getDefaultIcon());
        assertThat(theme.getPrimaryColor()).isEqualTo(Discipline.RACING.getPrimaryColor());
        assertThat(theme.getCustomAttributes()).containsEntry("bannerTheme", "racing");
    }

    @Test
    void setActiveDiscipline_updatesStateAndIgnoresNull() {
        disciplineService.setActiveDiscipline(null);
        assertThat(disciplineService.getActiveDiscipline()).isEqualTo(Discipline.RACING);

        Discipline target = Discipline.values()[Discipline.values().length - 1];
        disciplineService.setActiveDiscipline(target);

        assertThat(disciplineService.getActiveDiscipline()).isEqualTo(target);
        assertThat(disciplineService.getActiveTheme().getDisciplineId()).isEqualTo(target.name());
    }

    @Test
    void getAllThemes_returnsOneDtoPerDiscipline() {
        List<DisciplineThemeDTO> themes = disciplineService.getAllThemes();

        assertThat(themes).hasSize(Discipline.values().length);
        assertThat(themes).extracting(DisciplineThemeDTO::getDisciplineId)
                .containsExactly(java.util.Arrays.stream(Discipline.values()).map(Enum::name).toArray(String[]::new));
    }
}

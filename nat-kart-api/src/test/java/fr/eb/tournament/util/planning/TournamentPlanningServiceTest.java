package fr.eb.tournament.util.planning;

import fr.eb.tournament.dto.ConsoleConfigDTO;
import fr.eb.tournament.dto.TournamentPlanningDTO;
import fr.eb.tournament.dto.TournamentRequest;
import fr.eb.tournament.service.TournamentService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;
import java.util.Map;
import java.util.stream.LongStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TournamentPlanningServiceTest {

    @Test
    void generateInitialPlanningAndSwapsPreserveConstraints() {
        List<Console> consoles = List.of(
                new Console("SNES", 4, 4),
                new Console("N64", 4, 4),
                new Console("Wii", 4, 4),
                new Console("Switch", 4, 4));
        TournamentConfig config = new TournamentConfig(16, 2, 100, consoles, 50, 1);
        TournamentPlanningService service = new TournamentPlanningService(config);

        Planning initial = service.generateInitialPlanning();
        assertTrue(service.validatePlanning(initial));

        Map<String, Integer> encounters = service.calculateEncounters(initial);
        ScoreResult score = service.calculateScore(encounters);
        assertTrue(score.getScore() > 0);
        assertEquals(64, service.getPlanningHash(initial).length());

        Planning swapped1 = service.swap1IntraSession(initial);
        assertTrue(service.validatePlanning(swapped1));

        Planning swapped2 = service.swap2InterSessions(initial, encounters, true);
        assertTrue(service.validatePlanning(swapped2));
    }

    @Test
    void validatePlanningRejectsDuplicatePlayerInSession() {
        List<Console> consoles = List.of(
                new Console("C1", 2, 2),
                new Console("C2", 2, 2));
        TournamentConfig config = new TournamentConfig(4, 1, 10, consoles, 10, 1);
        TournamentPlanningService service = new TournamentPlanningService(config);

        Planning invalid = service.generateInitialPlanning();
        invalid.getGroupe("C1", 0, 0).set(0, 99);
        assertFalse(service.validatePlanning(invalid));
    }

    @Test
    void endToEndTournamentServiceGeneratesValidPlanningFor16Players() {
        TournamentService tournamentService = new TournamentService();
        List<Long> playerIds = LongStream.rangeClosed(1, 16).boxed().toList();
        List<ConsoleConfigDTO> consoles = List.of(
                new ConsoleConfigDTO(1L, 4),
                new ConsoleConfigDTO(2L, 4),
                new ConsoleConfigDTO(3L, 4),
                new ConsoleConfigDTO(4L, 4));
        TournamentRequest request = new TournamentRequest(playerIds, consoles, 2, 200, 100, 1);

        TournamentPlanningDTO planning = tournamentService.generatePlanning(request);

        assertNotNull(planning);
        assertEquals(4, planning.getSessions().size());
        assertNotNull(planning.getScoreInfo());
        assertTrue(planning.getScoreInfo().getScore() > 0);
    }

    @ParameterizedTest(name = "{0} players on {1} consoles of {2}")
    @CsvSource({"4,1,4", "8,1,4", "9,1,4", "12,2,4", "20,2,4", "36,5,4", "7,3,2", "2,4,4", "1,1,4"})
    void everyPlayerPlaysOnceOnEachConsoleWhateverTheirNumber(int players, int consoleCount, int playersPerGame) {
        List<Long> playerIds = LongStream.rangeClosed(1, players).boxed().toList();
        List<ConsoleConfigDTO> consoles = LongStream.rangeClosed(1, consoleCount)
                .mapToObj(id -> new ConsoleConfigDTO(id, playersPerGame))
                .toList();

        TournamentPlanningDTO planning = new TournamentService()
                .generatePlanning(new TournamentRequest(playerIds, consoles, 1, 50, 100, 1));

        for (ConsoleConfigDTO console : consoles) {
            List<List<Long>> groups = planning.getSessions().stream()
                    .flatMap(session -> session.getConsoles().stream())
                    .filter(session -> session.getConsoleId().equals(console.getConsoleId()))
                    .flatMap(session -> session.getGroupes().stream())
                    .map(TournamentPlanningDTO.GroupeDTO::getPlayerIds)
                    .toList();
            assertTrue(groups.stream().allMatch(group -> group.size() <= playersPerGame));
            assertEquals(playerIds, groups.stream().flatMap(List::stream).sorted().toList());
        }
    }

    @Test
    void emptyOptionsUseTheDefaultsAndDuplicatesAreRefused() {
        TournamentService service = new TournamentService();
        List<ConsoleConfigDTO> console = List.of(new ConsoleConfigDTO(1L, 4));

        assertEquals(1, service.generatePlanning(
                new TournamentRequest(List.of(1L, 2L), console, null, null, null, null)).getSessions().size());
        TournamentRequest duplicate = new TournamentRequest(List.of(1L, 1L), console, 1, 1, 1, 1);
        assertThrows(IllegalArgumentException.class, () -> service.generatePlanning(duplicate));
    }
}

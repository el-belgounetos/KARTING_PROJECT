package fr.eb.tournament.util.planning;

import fr.eb.tournament.dto.ConsoleConfigDTO;
import fr.eb.tournament.dto.TournamentPlanningDTO;
import fr.eb.tournament.dto.TournamentRequest;
import fr.eb.tournament.service.TournamentService;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.stream.LongStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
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
}

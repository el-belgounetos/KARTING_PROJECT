package fr.eb.tournament.controller;

import fr.eb.tournament.dto.ConsoleConfigDTO;
import fr.eb.tournament.dto.TournamentPlanningDTO;
import fr.eb.tournament.dto.TournamentRequest;
import fr.eb.tournament.service.TournamentService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PlanningControllerTest {

    @Mock
    private TournamentService tournamentService;

    private PlanningController planningController;

    @BeforeEach
    void setUp() {
        planningController = new PlanningController(tournamentService);
    }

    @Test
    void generatePlanningRejectsEmptyPlayersOrConsoles() {
        TournamentRequest emptyRequest = new TournamentRequest();
        emptyRequest.setPlayerIds(List.of());
        emptyRequest.setConsoles(List.of());

        ResponseEntity<TournamentPlanningDTO> response = planningController.generatePlanning(emptyRequest);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
    }

    @Test
    void generatePlanningDelegatesValidRequestToService() {
        TournamentRequest request = new TournamentRequest();
        request.setPlayerIds(List.of(1L, 2L, 3L, 4L));
        request.setConsoles(List.of(new ConsoleConfigDTO(1L, 4)));
        TournamentPlanningDTO expected = new TournamentPlanningDTO();
        when(tournamentService.generatePlanning(request)).thenReturn(expected);

        ResponseEntity<TournamentPlanningDTO> response = planningController.generatePlanning(request);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertSame(expected, response.getBody());
        verify(tournamentService).generatePlanning(request);
    }
}

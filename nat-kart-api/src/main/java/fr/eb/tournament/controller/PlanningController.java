package fr.eb.tournament.controller;

import fr.eb.tournament.dto.TournamentPlanningDTO;
import fr.eb.tournament.dto.TournamentRequest;
import fr.eb.tournament.service.TournamentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST controller exposing tournament session planning generation to the admin UI.
 */
@RestController
@RequestMapping("/api/admin/planning")
@RequiredArgsConstructor
@Tag(name = "Tournament Planning", description = "Endpoints for generating balanced multi-console tournament schedules")
public class PlanningController {

    private final TournamentService tournamentService;

    @PostMapping("/generate")
    @Operation(summary = "Generate an optimized tournament planning across consoles")
    public ResponseEntity<TournamentPlanningDTO> generatePlanning(@Valid @RequestBody TournamentRequest request) {
        if (request == null
                || request.getPlayerIds() == null
                || request.getPlayerIds().isEmpty()
                || request.getConsoles() == null
                || request.getConsoles().isEmpty()) {
            return ResponseEntity.badRequest().build();
        }
        return ResponseEntity.ok(tournamentService.generatePlanning(request));
    }
}

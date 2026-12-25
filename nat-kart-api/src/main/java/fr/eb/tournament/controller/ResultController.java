package fr.eb.tournament.controller;

import fr.eb.tournament.dto.ResultRequestDTO;
import fr.eb.tournament.dto.ResultResponseDTO;
import fr.eb.tournament.service.ResultLine;
import fr.eb.tournament.service.ResultService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Adds a result to a player.
 */
@RestController
@RequestMapping("/api/results")
@RequiredArgsConstructor
@Tag(name = "Results", description = "Adds points, victory and history of a result in one operation")
public class ResultController {

    private final ResultService resultService;

    @PostMapping
    @Operation(summary = "Add a result to a player: 201 when recorded, 200 when this request was already recorded")
    public ResponseEntity<ResultResponseDTO> addResult(@Valid @RequestBody ResultRequestDTO request) {
        boolean added = resultService.addResults(request.getRequestId(), List.of(new ResultLine(
                request.getPlayerId(),
                request.getPoints(),
                request.isVictory(),
                request.getConsoleName(),
                request.getConsolePicture(),
                request.getCupName(),
                request.getCupPicture())));
        return ResponseEntity.status(added ? HttpStatus.CREATED : HttpStatus.OK)
                .body(new ResultResponseDTO(!added));
    }
}

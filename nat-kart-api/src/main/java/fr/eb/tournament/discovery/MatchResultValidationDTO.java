package fr.eb.tournament.discovery;

import fr.eb.tournament.dto.ResultRequestDTO;
import fr.eb.tournament.entity.ProcessedRequestEntity;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Payload sent by the organizer when validating match scores from a station.
 * Confirms the player identity for each controller slot before awarding points.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MatchResultValidationDTO {
    /** Identifies the match: sent back unchanged, it makes a second sending harmless. */
    @Size(max = ProcessedRequestEntity.MAX_ID_LENGTH, message = "L'identifiant du match est trop long")
    private String requestId;
    private String stationId;
    @Size(max = ResultRequestDTO.MAX_NAME_LENGTH, message = "Le nom de la console est trop long")
    private String consoleName;
    @Size(max = ResultRequestDTO.MAX_NAME_LENGTH, message = "Le nom de l'image de la console est trop long")
    private String consolePicture;
    @Size(max = ResultRequestDTO.MAX_NAME_LENGTH, message = "Le titre du jeu est trop long")
    private String gameTitle;
    @Size(max = ResultRequestDTO.MAX_NAME_LENGTH, message = "Le nom de la coupe est trop long")
    private String stageOrTrack;
    @Size(max = ResultRequestDTO.MAX_NAME_LENGTH, message = "Le nom de l'image de la coupe est trop long")
    private String cupPicture;
    /** What the organiser has to know about these results, for example that the game sent nothing. */
    private String notice;
    private List<SlotResultDTO> results;
}

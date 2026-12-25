package fr.eb.tournament.dto;

import fr.eb.tournament.entity.ProcessedRequestEntity;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * One result to ADD to a player: the points are those of this result, never a total.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ResultRequestDTO {

    public static final int MAX_POINTS = 1000;
    public static final int MAX_NAME_LENGTH = 100;

    /** Drawn by the sender, kept when it sends the same result again. */
    @NotBlank(message = "L'identifiant d'envoi est obligatoire")
    @Size(max = ProcessedRequestEntity.MAX_ID_LENGTH, message = "L'identifiant d'envoi est trop long")
    private String requestId;

    @NotNull(message = "Le joueur est obligatoire")
    private Long playerId;

    /** Negative to correct a former entry. */
    @NotNull(message = "Les points sont obligatoires")
    @Min(value = -MAX_POINTS, message = "Les points doivent être compris entre -1000 et 1000")
    @Max(value = MAX_POINTS, message = "Les points doivent être compris entre -1000 et 1000")
    private Integer points;

    /** Absent means no victory: a result is never refused for want of it. */
    private Boolean victory;

    @NotBlank(message = "La console est obligatoire")
    @Size(max = MAX_NAME_LENGTH, message = "Le nom de la console est trop long")
    private String consoleName;

    @Size(max = MAX_NAME_LENGTH, message = "Le nom de l'image de la console est trop long")
    private String consolePicture;

    @NotBlank(message = "La coupe est obligatoire")
    @Size(max = MAX_NAME_LENGTH, message = "Le nom de la coupe est trop long")
    private String cupName;

    @Size(max = MAX_NAME_LENGTH, message = "Le nom de l'image de la coupe est trop long")
    private String cupPicture;

    public boolean isVictory() {
        return Boolean.TRUE.equals(victory);
    }
}

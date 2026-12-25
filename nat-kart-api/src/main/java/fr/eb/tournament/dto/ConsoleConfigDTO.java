package fr.eb.tournament.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Configuration for a console in the tournament.
 * Links to existing ConsoleDTO by ID + adds tournament-specific config.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ConsoleConfigDTO {
    @NotNull(message = "L'identifiant de la console est obligatoire")
    private Long consoleId; // ID of the console (links to ConsoleDTO)
    @Min(value = 1, message = "Il faut au moins 1 joueur par partie")
    @Max(value = 8, message = "Il faut au plus 8 joueurs par partie")
    private int joueursParPartie; // Players per game (3 or 4)

    // Note: nbGroupes is derived from the number of players and consoles, not stored
    // Note: couleur from ConsoleDTO (for display only)
}

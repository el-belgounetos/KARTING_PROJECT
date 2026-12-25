package fr.eb.tournament.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Parameters for tournament planning generation.
 * Not a persistent DTO, just input parameters for the algorithm.
 * Zero magic numbers: default algorithm thresholds defined as public constants.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class TournamentRequest {

    public static final int DEFAULT_NB_RELANCES = 3;
    public static final int DEFAULT_ITERATIONS_PAR_RELANCE = 5000;
    public static final int DEFAULT_DISPLAY_INTERVAL = 500;
    public static final int DEFAULT_EARLY_STOPPING_THRESHOLD = 1;

    // Same bounds as the administration screen: one request must not occupy the server for minutes
    public static final int MAX_PLAYERS = 200;
    public static final int MAX_CONSOLES = 20;
    public static final int MAX_NB_RELANCES = 20;
    public static final int MAX_ITERATIONS_PAR_RELANCE = 50_000;

    @Size(max = MAX_PLAYERS, message = "Il y a trop de joueurs pour un planning")
    private List<@NotNull(message = "Un joueur de la liste est vide") Long> playerIds; // IDs of participating players
    @Size(max = MAX_CONSOLES, message = "Il y a trop de consoles pour un planning")
    private List<@Valid @NotNull(message = "Une console de la liste est vide") ConsoleConfigDTO> consoles; // Console configurations

    // Optional algorithm parameters (with defaults, also used when a field is sent empty)
    @Min(value = 1, message = "Il faut au moins 1 relance")
    @Max(value = MAX_NB_RELANCES, message = "Il faut au plus 20 relances")
    private Integer nbRelances = DEFAULT_NB_RELANCES;

    @Min(value = 0, message = "Le nombre d'itérations ne peut pas être négatif")
    @Max(value = MAX_ITERATIONS_PAR_RELANCE, message = "Il faut au plus 50000 itérations par relance")
    private Integer nbIterationsParRelance = DEFAULT_ITERATIONS_PAR_RELANCE;
    private Integer displayInterval = DEFAULT_DISPLAY_INTERVAL;
    private Integer earlyStoppingThreshold = DEFAULT_EARLY_STOPPING_THRESHOLD;
}

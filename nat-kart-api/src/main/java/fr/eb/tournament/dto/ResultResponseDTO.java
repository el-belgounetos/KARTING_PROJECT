package fr.eb.tournament.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Outcome of a result sent by the organiser.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ResultResponseDTO {
    /** True when this same result had already been counted: nothing was added again. */
    private boolean alreadyRecorded;
}

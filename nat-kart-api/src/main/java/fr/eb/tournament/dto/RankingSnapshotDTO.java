package fr.eb.tournament.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Immutable read-only ranking snapshot pushed to an optional zero-server remote mirror.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class RankingSnapshotDTO {
    private String updatedAt;
    private List<RankingDTO> ranks;
}

package fr.eb.tournament.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Public status of the optional remote ranking mirror (never exposes auth tokens).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MirrorStatusDTO {
    private boolean enabled;
    private boolean pushConfigured;
    private boolean remoteQrAvailable;
    private String publicUrl;
    private Boolean lastSyncSuccess;
    private String lastSyncAt;
    private String lastError;
}

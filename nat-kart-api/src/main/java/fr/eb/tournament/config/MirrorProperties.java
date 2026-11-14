package fr.eb.tournament.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Externalized configuration for optional read-only remote ranking mirror.
 * Local database remains the single source of truth; mirror failures never block local play.
 */
@Data
@Component
@ConfigurationProperties(prefix = "mirror")
public class MirrorProperties {

    public static final int DEFAULT_TIMEOUT_MS = 2500;
    public static final String DEFAULT_SNAPSHOT_FILE_NAME = "ranking.json";

    private boolean enabled;
    private String pushUrl = "";
    private String publicUrl = "";
    private String authToken = "";
    private int timeoutMs = DEFAULT_TIMEOUT_MS;
    private String snapshotFileName = DEFAULT_SNAPSHOT_FILE_NAME;

    public boolean isRemoteQrAvailable() {
        return publicUrl != null && !publicUrl.isBlank();
    }

    public boolean isPushConfigured() {
        return enabled && pushUrl != null && !pushUrl.isBlank();
    }
}

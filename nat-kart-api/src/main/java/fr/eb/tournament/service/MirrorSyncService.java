package fr.eb.tournament.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import fr.eb.tournament.config.MirrorProperties;
import fr.eb.tournament.dto.MirrorStatusDTO;
import fr.eb.tournament.dto.RankingDTO;
import fr.eb.tournament.dto.RankingSnapshotDTO;
import fr.eb.tournament.event.RankingUpdatedEvent;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Asynchronous push-only mirror for sharing read-only tournament rankings remotely.
 * Local tournament operations never block or fail when the remote mirror is offline.
 */
@Slf4j
@Service
public class MirrorSyncService {

    public static final int HTTP_SUCCESS_MIN = 200;
    public static final int HTTP_SUCCESS_MAX = 299;
    public static final String GITHUB_GIST_HOST_MARKER = "api.github.com/gists/";
    public static final String CONTENT_TYPE_JSON = "application/json";
    public static final String HEADER_CONTENT_TYPE = "Content-Type";
    public static final String HEADER_AUTHORIZATION = "Authorization";
    public static final String HEADER_ACCEPT = "Accept";
    public static final String GITHUB_ACCEPT_VALUE = "application/vnd.github+json";
    public static final String BEARER_PREFIX = "Bearer ";

    private final MirrorProperties properties;
    private final RankingService rankingService;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;
    private final ExecutorService executor;

    private volatile Boolean lastSyncSuccess;
    private volatile String lastSyncAt;
    private volatile String lastError;

    @Autowired
    public MirrorSyncService(MirrorProperties properties, RankingService rankingService) {
        this(
                properties,
                rankingService,
                new ObjectMapper(),
                HttpClient.newBuilder()
                        .connectTimeout(Duration.ofMillis(Math.max(1, properties.getTimeoutMs())))
                        .build()
        );
    }

    MirrorSyncService(
            MirrorProperties properties,
            RankingService rankingService,
            ObjectMapper objectMapper,
            HttpClient httpClient) {
        this.properties = properties;
        this.rankingService = rankingService;
        this.objectMapper = objectMapper;
        this.httpClient = httpClient;
        this.executor = Executors.newSingleThreadExecutor(runnable -> {
            Thread thread = new Thread(runnable, "mirror-sync-worker");
            thread.setDaemon(true);
            return thread;
        });
    }

    @PreDestroy
    public void shutdown() {
        executor.shutdownNow();
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onRankingUpdated(RankingUpdatedEvent event) {
        if (!properties.isPushConfigured()) {
            return;
        }
        List<RankingDTO> ranks = rankingService.getAllRanks();
        executor.submit(() -> pushSnapshot(ranks));
    }

    public MirrorStatusDTO syncNow() {
        if (!properties.isPushConfigured()) {
            return getStatus();
        }
        pushSnapshot(rankingService.getAllRanks());
        return getStatus();
    }

    public MirrorStatusDTO getStatus() {
        return MirrorStatusDTO.builder()
                .enabled(properties.isEnabled())
                .pushConfigured(properties.isPushConfigured())
                .remoteQrAvailable(properties.isRemoteQrAvailable())
                .publicUrl(properties.getPublicUrl())
                .lastSyncSuccess(lastSyncSuccess)
                .lastSyncAt(lastSyncAt)
                .lastError(lastError)
                .build();
    }

    boolean pushSnapshot(List<RankingDTO> ranks) {
        try {
            RankingSnapshotDTO snapshot = new RankingSnapshotDTO(Instant.now().toString(), ranks);
            String snapshotJson = objectMapper.writeValueAsString(snapshot);
            boolean isGist = properties.getPushUrl().contains(GITHUB_GIST_HOST_MARKER);
            String payload = isGist
                    ? objectMapper.writeValueAsString(Map.of(
                            "files", Map.of(properties.getSnapshotFileName(), Map.of("content", snapshotJson))))
                    : snapshotJson;

            HttpRequest.Builder requestBuilder = HttpRequest.newBuilder()
                    .uri(URI.create(properties.getPushUrl().trim()))
                    .timeout(Duration.ofMillis(Math.max(1, properties.getTimeoutMs())))
                    .header(HEADER_CONTENT_TYPE, CONTENT_TYPE_JSON);

            if (isGist) {
                requestBuilder.header(HEADER_ACCEPT, GITHUB_ACCEPT_VALUE);
            }
            if (properties.getAuthToken() != null && !properties.getAuthToken().isBlank()) {
                requestBuilder.header(HEADER_AUTHORIZATION, BEARER_PREFIX + properties.getAuthToken().trim());
            }

            if (isGist) {
                requestBuilder.method("PATCH", HttpRequest.BodyPublishers.ofString(payload));
            } else {
                requestBuilder.POST(HttpRequest.BodyPublishers.ofString(payload));
            }

            HttpResponse<String> response = httpClient.send(
                    requestBuilder.build(),
                    HttpResponse.BodyHandlers.ofString());

            lastSyncAt = Instant.now().toString();
            if (response.statusCode() >= HTTP_SUCCESS_MIN && response.statusCode() <= HTTP_SUCCESS_MAX) {
                lastSyncSuccess = Boolean.TRUE;
                lastError = null;
                return true;
            }
            lastSyncSuccess = Boolean.FALSE;
            lastError = "HTTP " + response.statusCode();
            log.warn("Mirror push failed with status {}", response.statusCode());
            return false;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            recordFailure(e);
            return false;
        } catch (Exception e) {
            recordFailure(e);
            return false;
        }
    }

    private void recordFailure(Exception e) {
        lastSyncAt = Instant.now().toString();
        lastSyncSuccess = Boolean.FALSE;
        String message = e.getMessage();
        lastError = (message != null && !message.isBlank()) ? message : e.getClass().getSimpleName();
        log.warn("Mirror sync skipped (local tournament unaffected): {}", lastError);
    }
}

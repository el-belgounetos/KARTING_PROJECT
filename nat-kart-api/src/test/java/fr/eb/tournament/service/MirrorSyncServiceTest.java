package fr.eb.tournament.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import fr.eb.tournament.config.MirrorProperties;
import fr.eb.tournament.dto.RankingDTO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.IOException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MirrorSyncServiceTest {

    @Mock
    private RankingService rankingService;

    @Mock
    private HttpClient httpClient;

    private MirrorProperties properties;
    private MirrorSyncService mirrorSyncService;

    @BeforeEach
    void setUp() {
        properties = new MirrorProperties();
        properties.setEnabled(true);
        properties.setPushUrl("https://example.workers.dev/snapshot");
        properties.setPublicUrl("https://example.github.io/ranking");
        properties.setAuthToken("secret-token");
        mirrorSyncService = new MirrorSyncService(properties, rankingService, new ObjectMapper(), httpClient);
    }

    @Test
    @SuppressWarnings("unchecked")
    void pushSnapshotSendsStandardPostAndUpdatesStatusOnSuccess() throws Exception {
        HttpResponse<String> response = mock(HttpResponse.class);
        when(response.statusCode()).thenReturn(200);
        when(httpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class))).thenReturn(response);

        boolean ok = mirrorSyncService.pushSnapshot(List.of(new RankingDTO()));

        assertTrue(ok);
        ArgumentCaptor<HttpRequest> captor = ArgumentCaptor.forClass(HttpRequest.class);
        verify(httpClient).send(captor.capture(), any());
        assertEquals("POST", captor.getValue().method());
        assertEquals("Bearer secret-token", captor.getValue().headers().firstValue("Authorization").orElse(null));
        assertTrue(Boolean.TRUE.equals(mirrorSyncService.getStatus().getLastSyncSuccess()));
        assertNull(mirrorSyncService.getStatus().getLastError());
    }

    @Test
    @SuppressWarnings("unchecked")
    void pushSnapshotUsesPatchForGithubGistZeroServerMode() throws Exception {
        properties.setPushUrl("https://api.github.com/gists/abc123");
        HttpResponse<String> response = mock(HttpResponse.class);
        when(response.statusCode()).thenReturn(200);
        when(httpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class))).thenReturn(response);

        boolean ok = mirrorSyncService.pushSnapshot(List.of());

        assertTrue(ok);
        ArgumentCaptor<HttpRequest> captor = ArgumentCaptor.forClass(HttpRequest.class);
        verify(httpClient).send(captor.capture(), any());
        assertEquals("PATCH", captor.getValue().method());
        assertEquals("application/vnd.github+json", captor.getValue().headers().firstValue("Accept").orElse(null));
    }

    @Test
    @SuppressWarnings("unchecked")
    void pushSnapshotNeverThrowsWhenNetworkIsUnavailable() throws Exception {
        when(httpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
                .thenThrow(new IOException("Connection timed out"));

        boolean ok = mirrorSyncService.pushSnapshot(List.of());

        assertFalse(ok);
        assertFalse(Boolean.TRUE.equals(mirrorSyncService.getStatus().getLastSyncSuccess()));
        assertNotNull(mirrorSyncService.getStatus().getLastError());
    }
}

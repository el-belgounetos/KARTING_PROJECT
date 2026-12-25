package fr.eb.tournament.discovery;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import fr.eb.tournament.exception.StationUnavailableException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.net.ProxySelector;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

/**
 * Reads the live service of a station. It only sends GET requests, which change nothing there.
 */
@Slf4j
@Component
public class LiveServiceClient {

    public static final String CONSOLES_PATH = "/api/consoles";
    public static final String CUPS_PATH = "/api/cups";
    /** Far above a day of races: an answer that never ends must not fill the memory. */
    static final int MAX_ANSWER_BYTES = 8 * 1024 * 1024;
    private static final int HTTP_OK = 200;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final Duration timeout;
    private final HttpClient http;

    public LiveServiceClient(@Value("${discovery.station-timeout:PT3S}") Duration timeout) {
        this.timeout = timeout;
        // The station is on the local network: no proxy, and it has no reason to send us elsewhere
        this.http = HttpClient.newBuilder()
                .connectTimeout(timeout)
                .proxy(ProxySelector.of(null))
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
    }

    public JsonNode readConsoles(DiscoveredConsoleDTO station) {
        return read(station, CONSOLES_PATH, null);
    }

    public JsonNode readCups(DiscoveredConsoleDTO station, String consoleId) {
        return read(station, CUPS_PATH, "console=" + consoleId);
    }

    private JsonNode read(DiscoveredConsoleDTO station, String path, String query) {
        try {
            URI address = new URI("http", null, station.getIpAddress(), station.getPort(), path, query, null);
            HttpRequest request = HttpRequest.newBuilder(address).timeout(timeout).GET().build();
            HttpResponse<InputStream> response = http.send(request, HttpResponse.BodyHandlers.ofInputStream());
            try (InputStream body = response.body()) {
                if (response.statusCode() != HTTP_OK) {
                    throw new StationUnavailableException("Le poste « " + station.getStationName()
                            + " » a refusé la lecture (code " + response.statusCode() + "). "
                            + "Vérifiez que le service en direct est à jour.");
                }
                byte[] content = body.readNBytes(MAX_ANSWER_BYTES + 1);
                if (content.length > MAX_ANSWER_BYTES) {
                    throw unreadable(station, null);
                }
                return objectMapper.readTree(content);
            }
        } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
            throw unreadable(station, e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw unreachable(station, e);
        } catch (IOException | URISyntaxException | IllegalArgumentException e) {
            throw unreachable(station, e);
        }
    }

    private static StationUnavailableException unreachable(DiscoveredConsoleDTO station, Exception cause) {
        log.warn("[DISCOVERY] Station {} cannot be read at {}:{}: {}", station.getStationId(),
                station.getIpAddress(), station.getPort(), cause.toString());
        return new StationUnavailableException("Le poste « " + station.getStationName() + " » ne répond pas ("
                + station.getIpAddress() + ":" + station.getPort() + "). Vérifiez que le service en direct est lancé. "
                + "S'il tourne sur un autre PC, il doit être ouvert au réseau : \"host\": \"0.0.0.0\" "
                + "dans son fichier config.json.", cause);
    }

    private static StationUnavailableException unreadable(DiscoveredConsoleDTO station, Exception cause) {
        return new StationUnavailableException("La réponse du poste « " + station.getStationName()
                + " » est illisible. Vérifiez que le service en direct est à jour.", cause);
    }
}

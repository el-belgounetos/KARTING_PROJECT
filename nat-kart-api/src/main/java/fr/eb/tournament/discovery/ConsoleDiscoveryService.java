package fr.eb.tournament.discovery;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import fr.eb.tournament.exception.ResourceNotFoundException;
import fr.eb.tournament.util.LocalNetworkAddress;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Service responsible for event-driven network discovery of consoles
 * and station lifecycle management (approval, rejection, disconnection).
 * SOLID (SRP): Focused strictly on station discovery and registry.
 * Zero magic numbers: all timeouts, buffer sizes, and ports externalized or constant.
 */
@Slf4j
@Service
public class ConsoleDiscoveryService {

    public static final int DEFAULT_UDP_BUFFER_SIZE = 4096;
    public static final int DEFAULT_STATION_PORT = 8080;
    public static final int UUID_SUBSTRING_LENGTH = 8;
    public static final String DEFAULT_MANUAL_CONSOLE_TYPE = "Console Manuelle";
    public static final String DEFAULT_MANUAL_STATION_PREFIX = "Poste ";
    public static final String DEFAULT_DISCIPLINE = "RACING";
    public static final String UNKNOWN_CONSOLE = "Console inconnue";
    public static final String UNKNOWN_GAME = "Jeu inconnu";
    public static final String DEFAULT_OFFLINE_HOST = "offline";
    public static final int OFFLINE_PORT = 0;

    public static final String STATUS_DISCOVERED = "DISCOVERED";
    public static final String STATUS_MANUAL = "MANUAL";
    public static final String STATUS_APPROVED = "APPROVED";
    public static final String STATUS_REJECTED = "REJECTED";
    public static final String STATUS_DISCONNECTED = "DISCONNECTED";

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final MatchValidationService matchValidationService;

    @Value("${discovery.udp.port:45454}")
    private int udpPort;

    @Value("${discovery.udp.enabled:true}")
    private boolean udpEnabled;

    private final Map<String, DiscoveredConsoleDTO> consoleRegistry = new ConcurrentHashMap<>();
    private final AtomicBoolean running = new AtomicBoolean(false);
    private Thread udpListenerThread;
    private DatagramSocket udpSocket;

    public ConsoleDiscoveryService(MatchValidationService matchValidationService) {
        this.matchValidationService = matchValidationService;
    }

    @PostConstruct
    public void startListener() {
        if (!udpEnabled) {
            log.info("[DISCOVERY] UDP network discovery listener disabled by configuration");
            return;
        }

        running.set(true);
        udpListenerThread = new Thread(this::listenUdpBeacons, "ConsoleDiscovery-UDP");
        udpListenerThread.setDaemon(true);
        udpListenerThread.start();
        log.info("[DISCOVERY] Listening for console discovery beacons on UDP port {}", udpPort);
    }

    @PreDestroy
    public void stopListener() {
        running.set(false);
        if (udpSocket != null && !udpSocket.isClosed()) {
            udpSocket.close();
        }
        if (udpListenerThread != null) {
            udpListenerThread.interrupt();
        }
        log.info("[DISCOVERY] Discovery service stopped");
    }

    private void listenUdpBeacons() {
        byte[] buffer = new byte[DEFAULT_UDP_BUFFER_SIZE];
        try {
            udpSocket = new DatagramSocket(null);
            udpSocket.setReuseAddress(true);
            udpSocket.bind(new InetSocketAddress(udpPort));

            while (running.get() && !Thread.currentThread().isInterrupted()) {
                DatagramPacket packet = new DatagramPacket(buffer, buffer.length);
                udpSocket.receive(packet);

                String payload = new String(packet.getData(), packet.getOffset(), packet.getLength(), StandardCharsets.UTF_8);
                String sourceIp = packet.getAddress().getHostAddress();

                processBeaconPayload(payload, sourceIp);
            }
        } catch (Exception e) {
            if (running.get()) {
                log.warn("[DISCOVERY] UDP discovery socket error: {}", e.getMessage());
            }
        }
    }

    /**
     * Reads a UDP beacon. Anything on the network can reach this port: a bad packet is ignored.
     */
    public void processBeaconPayload(String payload, String senderIp) {
        try {
            Map<String, Object> beacon = objectMapper.readValue(payload, new TypeReference<>() {});
            registerBeacon(beacon, senderIp);
        } catch (Exception e) {
            log.debug("[DISCOVERY] Invalid beacon received: {}", e.getMessage());
        }
    }

    /**
     * Registers a station or refreshes the one already known, for the UDP and the HTTP beacons.
     * Names are read in snake_case (the live service) and in camelCase (the names of this API).
     * A known station keeps its approval and its players.
     *
     * @throws IllegalArgumentException when the station does not say who it is: none is invented
     */
    public void registerBeacon(Map<String, Object> beacon, String senderIp) {
        String stationId = text(beacon, "station_id", "stationId")
                .orElseThrow(() -> new IllegalArgumentException(
                        "Balise refusée : l'identifiant du poste (station_id) est absent."));
        Optional<String> address = text(beacon, "host", "ip_address", "ipAddress")
                .map(host -> reachableAddress(host, senderIp));
        Optional<Integer> port = number(beacon, "port");
        Optional<String> consoleName = text(beacon, "console_name", "consoleName", "detectedConsoleType",
                "console_id", "consoleId");
        Optional<String> gameTitle = text(beacon, "game_title", "gameTitle", "detectedGameTitle");
        Optional<String> discipline = text(beacon, "discipline", "detectedDiscipline");
        Instant now = Instant.now();

        consoleRegistry.compute(stationId, (id, known) -> {
            if (known == null) {
                log.info("[DISCOVERY] Discovered new console: {} at {}", stationId, address.orElse(senderIp));
                return DiscoveredConsoleDTO.builder()
                        .stationId(stationId)
                        .stationName(text(beacon, "station_name", "stationName").orElse(stationId))
                        .ipAddress(address.orElse(senderIp))
                        .port(port.orElse(DEFAULT_STATION_PORT))
                        .detectedConsoleType(consoleName.orElse(UNKNOWN_CONSOLE))
                        .detectedGameTitle(gameTitle.orElse(UNKNOWN_GAME))
                        .detectedDiscipline(discipline.orElse(DEFAULT_DISCIPLINE))
                        .status(STATUS_DISCOVERED)
                        .confirmedConsoleType(consoleName.orElse(UNKNOWN_CONSOLE))
                        .confirmedDiscipline(discipline.orElse(DEFAULT_DISCIPLINE))
                        .playerSlots(new HashMap<>())
                        .playerSlotIds(new HashMap<>())
                        .firstSeen(now)
                        .lastSeen(now)
                        .latestTelemetry(Collections.emptyMap())
                        .build();
            }
            known.setLastSeen(now);
            if (!STATUS_APPROVED.equals(known.getStatus())) {
                // An accepted station is read at its address: a beacon must not send us to another PC
                address.ifPresent(known::setIpAddress);
                port.ifPresent(known::setPort);
            }
            consoleName.ifPresent(known::setDetectedConsoleType);
            gameTitle.ifPresent(known::setDetectedGameTitle);
            if (STATUS_DISCOVERED.equals(known.getStatus())) {
                // Nobody has confirmed it yet: follow the game that has just been started
                consoleName.ifPresent(known::setConfirmedConsoleType);
            }
            return known;
        });
    }

    /**
     * A station open only to its own PC announces 127.0.0.1. Seen from here that address is this PC:
     * keep the sender's one, so that another station is never read in its place.
     */
    private static String reachableAddress(String host, String senderIp) {
        boolean onlyItsOwnPc = "localhost".equalsIgnoreCase(host) || host.startsWith("127.");
        return onlyItsOwnPc && senderIp != null && !LocalNetworkAddress.isThisPc(senderIp) ? senderIp : host;
    }

    private static Optional<String> text(Map<String, Object> beacon, String... names) {
        return Arrays.stream(names)
                .map(beacon::get)
                .filter(String.class::isInstance)
                .map(String.class::cast)
                .filter(value -> !value.isBlank())
                .findFirst();
    }

    private static Optional<Integer> number(Map<String, Object> beacon, String name) {
        return beacon.get(name) instanceof Number value ? Optional.of(value.intValue()) : Optional.empty();
    }

    public List<DiscoveredConsoleDTO> getAllDiscoveredConsoles() {
        return new ArrayList<>(consoleRegistry.values());
    }

    public Optional<DiscoveredConsoleDTO> getConsoleById(String stationId) {
        return Optional.ofNullable(consoleRegistry.get(stationId));
    }

    public DiscoveredConsoleDTO requireConsole(String stationId) {
        return getConsoleById(stationId).orElseThrow(() -> new ResourceNotFoundException(
                "Ce poste n'est plus connu. Attendez qu'il s'annonce de nouveau, puis rechargez la page."));
    }

    public DiscoveredConsoleDTO createManualStation(ManualStationCreationDTO dto) {
        String stationId = "manual-" + UUID.randomUUID().toString().substring(0, UUID_SUBSTRING_LENGTH);
        Instant now = Instant.now();
        int slots = (dto.getNumSlots() != null && dto.getNumSlots() > 0)
                ? dto.getNumSlots()
                : MatchValidationService.DEFAULT_SLOTS_COUNT;
        String discipline = dto.getDiscipline() != null ? dto.getDiscipline() : DEFAULT_DISCIPLINE;
        String consoleType = dto.getConsoleType() != null ? dto.getConsoleType() : DEFAULT_MANUAL_CONSOLE_TYPE;
        String stationName = dto.getStationName() != null ? dto.getStationName() : DEFAULT_MANUAL_STATION_PREFIX + consoleType;

        Map<String, String> playerSlots = dto.getPlayerSlots() != null ? new HashMap<>(dto.getPlayerSlots()) : new HashMap<>();
        Map<String, Long> playerSlotIds = dto.getPlayerSlotIds() != null ? new HashMap<>(dto.getPlayerSlotIds()) : new HashMap<>();

        DiscoveredConsoleDTO manualConsole = DiscoveredConsoleDTO.builder()
                .stationId(stationId)
                .stationName(stationName)
                .ipAddress(DEFAULT_OFFLINE_HOST)
                .port(OFFLINE_PORT)
                .detectedConsoleType(consoleType)
                .detectedGameTitle("Saisie Manuelle")
                .detectedDiscipline(discipline)
                .status(STATUS_MANUAL)
                .confirmedConsoleType(consoleType)
                .confirmedDiscipline(discipline)
                .playerSlots(playerSlots)
                .playerSlotIds(playerSlotIds)
                .firstSeen(now)
                .lastSeen(now)
                .latestTelemetry(Collections.emptyMap())
                .build();

        consoleRegistry.put(stationId, manualConsole);

        // Pre-create staged results ready for score entry using MatchValidationService (DRY)
        List<SlotResultDTO> initialSlots = matchValidationService.buildDefaultSlotResults(slots, playerSlots, playerSlotIds);
        matchValidationService.stageResults(stationId, MatchResultValidationDTO.builder()
                .stationId(stationId)
                .gameTitle("Session Manuelle")
                .stageOrTrack(MatchValidationService.DEFAULT_STAGE_TITLE)
                .notice(MatchValidationService.NOTHING_RECEIVED)
                .results(initialSlots)
                .build());

        log.info("[MANUAL] Created manual game station: {} [{}] with {} slots", stationName, consoleType, slots);
        return manualConsole;
    }

    public DiscoveredConsoleDTO approveConsole(String stationId, ConsoleApprovalRequestDTO request) {
        DiscoveredConsoleDTO console = consoleRegistry.get(stationId);
        if (console == null) {
            throw new NoSuchElementException("Console station not found: " + stationId);
        }

        if (request.getStationName() != null && !request.getStationName().isBlank()) {
            console.setStationName(request.getStationName());
        }
        if (request.getConfirmedConsoleType() != null && !request.getConfirmedConsoleType().isBlank()) {
            console.setConfirmedConsoleType(request.getConfirmedConsoleType());
        }
        if (request.getConfirmedDiscipline() != null && !request.getConfirmedDiscipline().isBlank()) {
            console.setConfirmedDiscipline(request.getConfirmedDiscipline());
        }
        if (request.getPlayerSlots() != null) {
            console.setPlayerSlots(request.getPlayerSlots());
        }
        if (request.getPlayerSlotIds() != null) {
            console.setPlayerSlotIds(request.getPlayerSlotIds());
        }

        console.setStatus(STATUS_APPROVED);
        log.info("[DISCOVERY] Administrator approved console: {} as [{}] with player mapping: {}",
                stationId, console.getConfirmedConsoleType(), console.getPlayerSlots());
        return console;
    }

    public DiscoveredConsoleDTO rejectConsole(String stationId) {
        DiscoveredConsoleDTO console = consoleRegistry.get(stationId);
        if (console == null) {
            throw new NoSuchElementException("Console station not found: " + stationId);
        }
        console.setStatus(STATUS_REJECTED);
        log.info("[DISCOVERY] Administrator rejected console: {}", stationId);
        return console;
    }

    public DiscoveredConsoleDTO disconnectConsole(String stationId) {
        DiscoveredConsoleDTO console = consoleRegistry.get(stationId);
        if (console == null) {
            throw new NoSuchElementException("Console station not found: " + stationId);
        }
        console.setStatus(STATUS_DISCONNECTED);
        log.info("[DISCOVERY] Administrator disconnected console: {}", stationId);
        return console;
    }

    public MatchResultValidationDTO getStagedResults(String stationId) {
        DiscoveredConsoleDTO console = consoleRegistry.get(stationId);
        if (console == null) {
            throw new NoSuchElementException("Console station not found: " + stationId);
        }
        int slots = MatchValidationService.DEFAULT_SLOTS_COUNT;
        return matchValidationService.getOrCreateStagedResults(
                stationId,
                console.getDetectedGameTitle(),
                slots,
                console.getPlayerSlots(),
                console.getPlayerSlotIds()
        );
    }

    public void updateStagedResults(String stationId, MatchResultValidationDTO results) {
        matchValidationService.stageResults(stationId, results);
    }

    public DiscoveredConsoleDTO commitMatchResults(MatchResultValidationDTO validationDTO) {
        if (validationDTO == null) {
            throw new IllegalArgumentException("Validation results cannot be null");
        }
        DiscoveredConsoleDTO console = consoleRegistry.get(validationDTO.getStationId());
        if (console != null && validationDTO.getConsoleName() == null) {
            validationDTO.setConsoleName(console.getConfirmedConsoleType());
        }
        matchValidationService.commitMatchResults(validationDTO);
        return console;
    }
}

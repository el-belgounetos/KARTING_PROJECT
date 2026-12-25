package fr.eb.tournament.util;

import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.net.DatagramSocket;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.NetworkInterface;
import java.util.Collections;
import java.util.Optional;

/**
 * Address of this PC on the local network. Phones do not resolve the name of a Windows PC, they need the address.
 */
@Slf4j
public final class LocalNetworkAddress {

    /** Address reserved for documentation (RFC 5737): it only makes the system choose a network card. */
    private static final String PROBE_ADDRESS = "192.0.2.1";
    private static final int PROBE_PORT = 9;

    private LocalNetworkAddress() {
    }

    public static Optional<String> find() {
        return fromDefaultRoute().or(LocalNetworkAddress::fromNetworkCards);
    }

    /** True when this address belongs to this PC. The text must be an address: no name is looked up. */
    public static boolean isThisPc(String ipAddress) {
        try {
            InetAddress address = InetAddress.ofLiteral(ipAddress);
            return address.isLoopbackAddress() || NetworkInterface.getByInetAddress(address) != null;
        } catch (IOException | IllegalArgumentException e) {
            log.debug("Address {} could not be compared: {}", ipAddress, e.getMessage());
            return false;
        }
    }

    /** Connecting a UDP socket sends nothing. */
    private static Optional<String> fromDefaultRoute() {
        try (DatagramSocket socket = new DatagramSocket()) {
            socket.connect(new InetSocketAddress(PROBE_ADDRESS, PROBE_PORT));
            return usable(socket.getLocalAddress());
        } catch (IOException e) {
            log.debug("No default route, reading the network cards: {}", e.getMessage());
            return Optional.empty();
        }
    }

    private static Optional<String> fromNetworkCards() {
        try {
            for (NetworkInterface card : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!card.isUp() || card.isLoopback()) {
                    continue;
                }
                Optional<String> address = card.inetAddresses()
                        .filter(InetAddress::isSiteLocalAddress)
                        .flatMap(candidate -> usable(candidate).stream())
                        .findFirst();
                if (address.isPresent()) {
                    return address;
                }
            }
        } catch (IOException e) {
            log.warn("Network cards could not be read: {}", e.getMessage());
        }
        return Optional.empty();
    }

    private static Optional<String> usable(InetAddress address) {
        return address instanceof Inet4Address && !address.isLoopbackAddress() && !address.isAnyLocalAddress()
                ? Optional.of(address.getHostAddress())
                : Optional.empty();
    }
}

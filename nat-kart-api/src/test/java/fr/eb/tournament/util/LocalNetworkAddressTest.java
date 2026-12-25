package fr.eb.tournament.util;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class LocalNetworkAddressTest {

    @Test
    void theAddressFoundCanBeReachedFromAPhone() {
        // Empty on a PC without network: then there is no address to give
        assertThat(LocalNetworkAddress.find().stream()).allSatisfy(address -> assertThat(address)
                .matches("\\d{1,3}(\\.\\d{1,3}){3}")
                .doesNotStartWith("127.")
                .isNotEqualTo("0.0.0.0"));
    }
}

package fr.eb.tournament.service;

import com.google.zxing.WriterException;
import org.junit.jupiter.api.Test;

import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class QRCodeServiceTest {

    private static final int QR_SIZE = 128;

    private final QRCodeService qrCodeService = new QRCodeService();

    @Test
    void generateQRCode_returnsValidPngBytes() throws WriterException, IOException {
        byte[] bytes = qrCodeService.generateQRCode("http://localhost:4200/ranking", QR_SIZE, QR_SIZE);

        assertThat(bytes).isNotEmpty();
        assertThat(bytes[0]).isEqualTo((byte) 0x89);
        assertThat(bytes[1]).isEqualTo((byte) 'P');
        assertThat(bytes[2]).isEqualTo((byte) 'N');
        assertThat(bytes[3]).isEqualTo((byte) 'G');
    }

    @Test
    void generateQRCode_rejectsEmptyText() {
        assertThatThrownBy(() -> qrCodeService.generateQRCode("", QR_SIZE, QR_SIZE))
                .isInstanceOf(IllegalArgumentException.class);
    }
}

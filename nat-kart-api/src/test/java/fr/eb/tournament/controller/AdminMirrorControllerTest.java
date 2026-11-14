package fr.eb.tournament.controller;

import fr.eb.tournament.config.MirrorProperties;
import fr.eb.tournament.service.MirrorSyncService;
import fr.eb.tournament.service.PlayerService;
import fr.eb.tournament.service.QRCodeService;
import fr.eb.tournament.service.TeamService;
import fr.eb.tournament.service.TournamentConfigService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminMirrorControllerTest {

    @Mock
    private PlayerService playerService;
    @Mock
    private TeamService teamService;
    @Mock
    private TournamentConfigService tournamentConfigService;
    @Mock
    private QRCodeService qrCodeService;
    @Mock
    private MirrorSyncService mirrorSyncService;

    private MirrorProperties mirrorProperties;
    private AdminController adminController;

    @BeforeEach
    void setUp() {
        mirrorProperties = new MirrorProperties();
        adminController = new AdminController(
                playerService,
                teamService,
                tournamentConfigService,
                qrCodeService,
                mirrorProperties,
                mirrorSyncService);
        ReflectionTestUtils.setField(adminController, "frontendUrl", "http://localhost:4200");
        ReflectionTestUtils.setField(adminController, "qrCodeWidth", 300);
        ReflectionTestUtils.setField(adminController, "qrCodeHeight", 300);
    }

    @Test
    void remoteQrCodeReturnsBadRequestWhenPublicUrlNotConfigured() {
        ResponseEntity<byte[]> response = adminController.generateQRCode("remote");
        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
    }

    @Test
    void remoteQrCodeEncodesPublicUrlWhenConfigured() throws Exception {
        mirrorProperties.setPublicUrl("https://tournament.example/ranking");
        when(qrCodeService.generateQRCode(eq("https://tournament.example/ranking"), anyInt(), anyInt()))
                .thenReturn(new byte[]{1, 2, 3});

        ResponseEntity<byte[]> response = adminController.generateQRCode("remote");

        assertEquals(HttpStatus.OK, response.getStatusCode());
        verify(qrCodeService).generateQRCode("https://tournament.example/ranking", 300, 300);
    }
}

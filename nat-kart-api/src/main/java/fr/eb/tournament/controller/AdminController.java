
package fr.eb.tournament.controller;

import fr.eb.tournament.config.MirrorProperties;
import fr.eb.tournament.dto.MirrorStatusDTO;
import fr.eb.tournament.dto.TournamentConfigDTO;
import fr.eb.tournament.dto.TeamStatsDTO;
import fr.eb.tournament.service.MirrorSyncService;
import fr.eb.tournament.service.PlayerService;
import fr.eb.tournament.service.TeamService;
import fr.eb.tournament.service.TournamentConfigService;
import fr.eb.tournament.service.QRCodeService;
import fr.eb.tournament.util.LocalNetworkAddress;
import org.springframework.beans.factory.annotation.Value;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin")
public class AdminController {

    public static final String LOCALHOST_HOSTNAME = "localhost";
    public static final String LOCALHOST_IPV4 = "127.0.0.1";
    public static final String RANKING_PATH = "/ranking";
    public static final String QR_MODE_REMOTE = "remote";

    private final PlayerService playerService;
    private final TeamService teamService;
    private final TournamentConfigService tournamentConfigService;
    private final QRCodeService qrCodeService;
    private final MirrorProperties mirrorProperties;
    private final MirrorSyncService mirrorSyncService;

	@Value("${frontend.url}")
	private String frontendUrl;

    @Value("${qrcode.width:300}")
    private int qrCodeWidth;

    @Value("${qrcode.height:300}")
    private int qrCodeHeight;

    public AdminController(
            PlayerService playerService,
            TeamService teamService,
            TournamentConfigService tournamentConfigService,
            QRCodeService qrCodeService,
            MirrorProperties mirrorProperties,
            MirrorSyncService mirrorSyncService) {
        this.playerService = playerService;
        this.teamService = teamService;
        this.tournamentConfigService = tournamentConfigService;
        this.qrCodeService = qrCodeService;
        this.mirrorProperties = mirrorProperties;
        this.mirrorSyncService = mirrorSyncService;
    }

    @PostMapping("/generate-players/{count}")
    public void generatePlayers(
            @PathVariable int count,
            @RequestParam(defaultValue = "true") boolean assignImage) {
        playerService.generatePlayers(count, assignImage);
    }

    @DeleteMapping("/players")
    public void deleteAllPlayers() {
        playerService.deleteAllPlayers();
    }

    @GetMapping("/stats")
    public fr.eb.tournament.dto.PlayerStatsDTO getStats() {
        return playerService.getPlayerStats();
    }

    // ========== Team Management Endpoints ==========

    @PostMapping("/generate-teams/{count}")
    public void generateTeams(
            @PathVariable int count,
            @RequestParam(defaultValue = "true") boolean assignLogo) {
        teamService.generateTeams(count, assignLogo);
    }

    @DeleteMapping("/teams")
    public void deleteAllTeams() {
        teamService.deleteAllTeams();
    }

    @GetMapping("/team-stats")
    public TeamStatsDTO getTeamStats() {
        return teamService.getTeamStats();
    }

    // ========== Tournament Configuration Endpoints ==========

    @GetMapping("/tournament-config")
    public TournamentConfigDTO getTournamentConfig() {
        return tournamentConfigService.getConfig();
    }

    @PutMapping("/tournament-config")
    public TournamentConfigDTO updateTournamentConfig(@Valid @RequestBody TournamentConfigDTO configDTO) {
        return tournamentConfigService.updateConfig(configDTO);
    }
	// ========== Mirror & QR Code Endpoints ==========

	@GetMapping("/mirror/status")
	public MirrorStatusDTO getMirrorStatus() {
		return mirrorSyncService.getStatus();
	}

	@PostMapping("/mirror/sync")
	public MirrorStatusDTO triggerMirrorSync() {
		return mirrorSyncService.syncNow();
	}

	@GetMapping("/qrcode")
	public org.springframework.http.ResponseEntity<byte[]> generateQRCode(
			@RequestParam(defaultValue = "local") String mode) {
		try {
			String rankingUrl;
			if (QR_MODE_REMOTE.equalsIgnoreCase(mode)) {
				if (!mirrorProperties.isRemoteQrAvailable()) {
					return org.springframework.http.ResponseEntity.badRequest().build();
				}
				rankingUrl = mirrorProperties.getPublicUrl().trim();
			} else {
				// Utilise l'URL du frontend configurée dans application.yml
				rankingUrl = frontendUrl + RANKING_PATH;

				// Un téléphone ne connaît pas « localhost » : y mettre l'adresse de ce PC sur le réseau
				if (rankingUrl.contains(LOCALHOST_HOSTNAME) || rankingUrl.contains(LOCALHOST_IPV4)) {
					String networkAddress = LocalNetworkAddress.find().orElse(LOCALHOST_HOSTNAME);
					rankingUrl = rankingUrl.replace(LOCALHOST_HOSTNAME, networkAddress);
					rankingUrl = rankingUrl.replace(LOCALHOST_IPV4, networkAddress);
				}
			}

			byte[] qrCode = qrCodeService.generateQRCode(rankingUrl, qrCodeWidth, qrCodeHeight);
			org.springframework.http.HttpHeaders headers = new org.springframework.http.HttpHeaders();
			headers.setContentType(org.springframework.http.MediaType.IMAGE_PNG);
			return new org.springframework.http.ResponseEntity<>(qrCode, headers, org.springframework.http.HttpStatus.OK);
		} catch (Exception e) {
			return org.springframework.http.ResponseEntity.status(org.springframework.http.HttpStatus.INTERNAL_SERVER_ERROR).build();
		}
	}
}
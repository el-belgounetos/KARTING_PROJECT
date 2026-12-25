package fr.eb.tournament.service;

import fr.eb.tournament.entity.HistoryEntity;
import fr.eb.tournament.entity.PlayerEntity;
import fr.eb.tournament.entity.ProcessedRequestEntity;
import fr.eb.tournament.exception.ConflictException;
import fr.eb.tournament.exception.ResourceNotFoundException;
import fr.eb.tournament.repository.HistoryRepository;
import fr.eb.tournament.repository.PlayerRepository;
import fr.eb.tournament.repository.ProcessedRequestRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;

/**
 * The only way to ADD a result, typed by the organiser or validated from a station.
 * Points, victory and history are written together or not at all, and a request sent twice counts once.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ResultService {

    private final RankingService rankingService;
    private final HistoryRepository historyRepository;
    private final PlayerRepository playerRepository;
    private final ProcessedRequestRepository processedRequestRepository;

    /**
     * Adds the result of one or several players.
     *
     * @param requestId identifier drawn by the sender, the same when it sends again
     * @param lines     what each player earned
     * @return false when this request had already been recorded: nothing is added
     */
    @Transactional
    public boolean addResults(String requestId, List<ResultLine> lines) {
        // First of all: two requests that arrive together are handled one after the other
        rankingService.lockRankings();

        String fingerprint = fingerprint(lines);
        Optional<ProcessedRequestEntity> previous = processedRequestRepository.findById(requestId);
        if (previous.isPresent()) {
            if (!previous.get().getFingerprint().equals(fingerprint)) {
                throw new ConflictException("Cet envoi a déjà été enregistré avec d'autres valeurs. "
                        + "Rien n'a été ajouté : vérifiez l'historique avant de recommencer.");
            }
            log.info("[RESULTAT] Envoi {} déjà enregistré, rien n'est ajouté", requestId);
            return false;
        }
        processedRequestRepository.save(
                new ProcessedRequestEntity(requestId, fingerprint, LocalDateTime.now()));

        // History before the points: the ranking reads the last result to separate two tied players
        lines.forEach(line -> historyRepository.save(toHistory(line)));
        lines.forEach(line -> rankingService.addPointsToPlayer(line.playerId(), line.points(), line.victory()));
        return true;
    }

    /**
     * Tells whether the points of this request have already been added.
     */
    public boolean isRecorded(String requestId) {
        return processedRequestRepository.existsById(requestId);
    }

    private HistoryEntity toHistory(ResultLine line) {
        PlayerEntity player = playerRepository.findById(line.playerId())
                .orElseThrow(() -> new ResourceNotFoundException("Joueur introuvable (identifiant "
                        + line.playerId() + "). Rien n'a été enregistré."));
        HistoryEntity history = new HistoryEntity();
        history.setPlayer(player);
        history.setPoints(line.points());
        history.setVictory(line.victory());
        history.setConsoleName(line.consoleName());
        history.setConsolePicture(line.consolePicture());
        history.setCupName(line.cupName());
        history.setCupPicture(line.cupPicture());
        return history;
    }

    private static String fingerprint(List<ResultLine> lines) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(lines.toString().getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is required by the Java platform", e);
        }
    }
}

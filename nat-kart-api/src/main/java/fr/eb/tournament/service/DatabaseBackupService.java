package fr.eb.tournament.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Copies the H2 database into a dated zip at regular intervals, while the tournament goes on.
 * To restore: stop the API and unzip the chosen copy into the data folder.
 */
@Slf4j
@Service
public class DatabaseBackupService {

    static final String BACKUP_PREFIX = "natkart-";
    static final String BACKUP_SUFFIX = ".zip";
    private static final String UNFINISHED_SUFFIX = ".part";
    private static final String H2 = "H2";
    /** Sorted by name, the copies are sorted by date. */
    private static final DateTimeFormatter TIMESTAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss-SSS");

    private final JdbcTemplate jdbcTemplate;
    private final boolean enabled;
    private final Path directory;
    private final int copiesKept;

    public DatabaseBackupService(
            JdbcTemplate jdbcTemplate,
            @Value("${backup.enabled:true}") boolean enabled,
            @Value("${backup.directory:./data/backups}") String directory,
            @Value("${backup.keep:100}") int copiesKept) {
        this.jdbcTemplate = jdbcTemplate;
        this.enabled = enabled;
        this.directory = Path.of(directory);
        this.copiesKept = copiesKept;
    }

    @Scheduled(initialDelayString = "PT10S", fixedDelayString = "${backup.interval:PT10M}")
    public void backupRegularly() {
        if (!enabled) {
            return;
        }
        try {
            backup();
        } catch (IOException | DataAccessException e) {
            log.error("[SAUVEGARDE] La base n'a pas pu être copiée dans {} : le tournoi continue sans copie récente",
                    directory.toAbsolutePath(), e);
        }
    }

    /**
     * @return the copy written, or nothing when the database is not an H2 file
     */
    Optional<Path> backup() throws IOException {
        if (!isH2File()) {
            log.debug("[SAUVEGARDE] Pas de fichier H2 à copier");
            return Optional.empty();
        }
        Files.createDirectories(directory);
        Path copy = directory.resolve(BACKUP_PREFIX + LocalDateTime.now().format(TIMESTAMP) + BACKUP_SUFFIX);
        Path unfinished = directory.resolve(copy.getFileName() + UNFINISHED_SUFFIX);
        jdbcTemplate.execute("BACKUP TO '" + unfinished.toAbsolutePath().toString().replace("'", "''") + "'");
        Files.move(unfinished, copy, StandardCopyOption.REPLACE_EXISTING);
        deleteOldCopies();
        log.info("[SAUVEGARDE] Base copiée dans {}", copy.toAbsolutePath());
        return Optional.of(copy);
    }

    private boolean isH2File() {
        ConnectionCallback<String> productName = connection -> connection.getMetaData().getDatabaseProductName();
        return H2.equals(jdbcTemplate.execute(productName))
                && jdbcTemplate.queryForObject("SELECT DATABASE_PATH()", String.class) != null;
    }

    private void deleteOldCopies() throws IOException {
        List<Path> copies;
        try (Stream<Path> files = Files.list(directory)) {
            copies = files
                    .filter(file -> file.getFileName().toString().startsWith(BACKUP_PREFIX))
                    .filter(file -> file.getFileName().toString().endsWith(BACKUP_SUFFIX))
                    .sorted(Comparator.reverseOrder())
                    .toList();
        }
        for (Path old : copies.stream().skip(copiesKept).toList()) {
            Files.delete(old);
        }
    }
}

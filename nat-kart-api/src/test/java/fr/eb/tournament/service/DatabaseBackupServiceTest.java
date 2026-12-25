package fr.eb.tournament.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import static org.assertj.core.api.Assertions.assertThat;

class DatabaseBackupServiceTest {

    private static final int COPIES_KEPT = 2;

    @TempDir
    Path folder;

    @Test
    void aCopyCanBeRestored() throws IOException {
        Path copy;
        try (DatabaseConnection database = new DatabaseConnection(url("data"))) {
            database.jdbc.execute("CREATE TABLE players (pseudo VARCHAR(30))");
            database.jdbc.update("INSERT INTO players VALUES ('Mario')");
            copy = service(database.jdbc, true).backup().orElseThrow();
            database.jdbc.update("DELETE FROM players");
        }

        unzip(copy, folder.resolve("restored"));

        try (DatabaseConnection restored = new DatabaseConnection(url("restored"))) {
            assertThat(restored.jdbc.queryForObject("SELECT pseudo FROM players", String.class)).isEqualTo("Mario");
        }
    }

    @Test
    void onlyTheLastCopiesAreKept() throws IOException {
        Files.createDirectories(backups());
        Path oldest = Files.writeString(backups().resolve("natkart-20200101-000000-000.zip"), "old");
        Path other = Files.writeString(backups().resolve("notes.txt"), "keep");
        try (DatabaseConnection database = new DatabaseConnection(url("data"))) {
            DatabaseBackupService service = service(database.jdbc, true);
            for (int i = 0; i < COPIES_KEPT; i++) {
                service.backup();
                Files.writeString(backups().resolve("natkart-2020010" + (i + 2) + "-000000-000.zip"), "old");
            }
            Path newest = service.backup().orElseThrow();

            assertThat(copies()).hasSize(COPIES_KEPT).contains(newest);
        }
        assertThat(oldest).doesNotExist();
        assertThat(other).exists();
    }

    @Test
    void aDatabaseInMemoryIsNotCopied() throws IOException {
        try (DatabaseConnection database = new DatabaseConnection("jdbc:h2:mem:backup-test")) {
            assertThat(service(database.jdbc, true).backup()).isEmpty();
        }
        assertThat(backups()).doesNotExist();
    }

    @Test
    void aDisabledBackupWritesNothing() {
        try (DatabaseConnection database = new DatabaseConnection(url("data"))) {
            service(database.jdbc, false).backupRegularly();
        }
        assertThat(backups()).doesNotExist();
    }

    private DatabaseBackupService service(JdbcTemplate jdbcTemplate, boolean enabled) {
        return new DatabaseBackupService(jdbcTemplate, enabled, backups().toString(), COPIES_KEPT);
    }

    private Path backups() {
        return folder.resolve("backups");
    }

    private String url(String directory) {
        return "jdbc:h2:file:" + folder.resolve(directory).resolve("natkart").toAbsolutePath();
    }

    private List<Path> copies() throws IOException {
        try (Stream<Path> files = Files.list(backups())) {
            return files.filter(file -> file.toString().endsWith(".zip")).toList();
        }
    }

    private static void unzip(Path archive, Path target) throws IOException {
        Files.createDirectories(target);
        try (ZipFile zip = new ZipFile(archive.toFile())) {
            for (ZipEntry entry : zip.stream().toList()) {
                try (InputStream content = zip.getInputStream(entry)) {
                    Files.copy(content, target.resolve(entry.getName()));
                }
            }
        }
    }

    private static final class DatabaseConnection implements AutoCloseable {
        private final SingleConnectionDataSource dataSource;
        private final JdbcTemplate jdbc;

        private DatabaseConnection(String url) {
            dataSource = new SingleConnectionDataSource(url, "sa", "", true);
            jdbc = new JdbcTemplate(dataSource);
        }

        @Override
        public void close() {
            dataSource.destroy();
        }
    }
}

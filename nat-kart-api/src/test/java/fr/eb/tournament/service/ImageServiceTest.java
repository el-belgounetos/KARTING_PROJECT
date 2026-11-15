package fr.eb.tournament.service;

import fr.eb.tournament.config.ImageUploadProperties;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockMultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ImageServiceTest {

    private static final int MAX_SIZE_MB = 2;
    private static final int COMPRESSION_THRESHOLD_MB = 1;
    private static final int TARGET_SIZE_MB = 1;
    private static final int OVERSIZED_BYTES = 3 * 1024 * 1024;
    private static final int SAMPLE_IMAGE_DIMENSION = 64;

    @TempDir
    Path tempDir;

    private String originalUserDir;
    private ImageService imageService;

    @BeforeEach
    void setUp() throws IOException {
        originalUserDir = System.getProperty("user.dir");
        Path apiDir = tempDir.resolve("api");
        Files.createDirectories(apiDir);
        System.setProperty("user.dir", apiDir.toString());

        ImageUploadProperties props = new ImageUploadProperties();
        props.setMaxSizeMb(MAX_SIZE_MB);
        props.setCompressionThresholdMb(COMPRESSION_THRESHOLD_MB);
        props.setTargetSizeMb(TARGET_SIZE_MB);
        imageService = new ImageService(props);
    }

    @AfterEach
    void tearDown() {
        System.setProperty("user.dir", originalUserDir);
    }

    @Test
    void extractPicturesFromFolder_filtersExcludedAndHandlesMissingDir() throws IOException {
        Path playersDir = tempDir.resolve("images/players");
        Files.createDirectories(playersDir);
        Files.writeString(playersDir.resolve("mario.png"), "png");
        Files.writeString(playersDir.resolve("luigi.png"), "png");
        Files.writeString(playersDir.resolve("secret_hidden.png"), "png");

        List<String> result = imageService.extractPicturesFromFolder("images/players", List.of("hidden"));

        assertThat(result).containsExactlyInAnyOrder("mario.png", "luigi.png");
        assertThat(imageService.extractPicturesFromFolder("images/nonexistent", List.of())).isEmpty();
    }

    @Test
    void saveImage_validatesAndSavesAndRejectsDuplicates() throws IOException {
        MockMultipartFile emptyFile = new MockMultipartFile("file", "empty.png", "image/png", new byte[0]);
        assertThatThrownBy(() -> imageService.saveImage(emptyFile, "images/players"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> imageService.saveImage(null, "images/players"))
                .isInstanceOf(IllegalArgumentException.class);

        MockMultipartFile hugeFile = new MockMultipartFile("file", "huge.png", "image/png", new byte[OVERSIZED_BYTES]);
        assertThatThrownBy(() -> imageService.saveImage(hugeFile, "images/players"))
                .isInstanceOf(IllegalArgumentException.class);

        MockMultipartFile badExt = new MockMultipartFile("file", "bad.txt", "text/plain", new byte[]{1, 2});
        assertThatThrownBy(() -> imageService.saveImage(badExt, "images/players"))
                .isInstanceOf(IllegalArgumentException.class);

        MockMultipartFile traversal = new MockMultipartFile("file", "../evil.png", "image/png", new byte[]{1, 2});
        assertThatThrownBy(() -> imageService.saveImage(traversal, "images/players"))
                .isInstanceOf(IllegalArgumentException.class);

        MockMultipartFile validFile = new MockMultipartFile("file", "peach 1.png", "image/png", new byte[]{1, 2, 3});
        String savedName = imageService.saveImage(validFile, "images/players");

        assertThat(savedName).isEqualTo("peach_1.png");
        assertThat(Files.exists(tempDir.resolve("images/players/peach_1.png"))).isTrue();

        MockMultipartFile duplicate = new MockMultipartFile("file", "peach_1.png", "image/png", new byte[]{1, 2, 3});
        assertThatThrownBy(() -> imageService.saveImage(duplicate, "images/players"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void deleteImage_deletesExistingAndReturnsFalseForMissing() throws IOException {
        Path teamDir = tempDir.resolve("images/team");
        Files.createDirectories(teamDir);
        Files.writeString(teamDir.resolve("logo.png"), "data");

        assertThat(imageService.deleteImage("logo.png", "images/team")).isTrue();
        assertThat(Files.exists(teamDir.resolve("logo.png"))).isFalse();
        assertThat(imageService.deleteImage("missing.png", "images/team")).isFalse();
        assertThatThrownBy(() -> imageService.deleteImage("../bad.png", "images/team"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> imageService.deleteImage(" ", "images/team"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void formatPictureName_and_findMatchingPicture() throws IOException {
        assertThat(imageService.formatPictureName("/images/consoles/SNES.png", "/images/consoles/"))
                .isEqualTo("SNES");

        Path playersDir = tempDir.resolve("images/players");
        Files.createDirectories(playersDir);
        Path target = playersDir.resolve("toad.png");
        Files.writeString(target, "img");

        assertThat(imageService.findMatchingPicture("toad.png")).isEqualTo(target.toString());
        assertThat(imageService.findMatchingPicture("unknown.png")).isNull();
        assertThatThrownBy(() -> imageService.findMatchingPicture("a/b.png"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void handleImageUploadAndDelete_returnAppropriateResponseEntities() throws IOException {
        MockMultipartFile validFile = new MockMultipartFile("file", "yoshi.png", "image/png", new byte[]{1, 2});
        ResponseEntity<?> okUpload = imageService.handleImageUpload(validFile, "images/players", () -> List.of("yoshi.png"));
        assertThat(okUpload.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(okUpload.getBody()).isEqualTo(List.of("yoshi.png"));

        ResponseEntity<?> badUpload = imageService.handleImageUpload(null, "images/players", List::of);
        assertThat(badUpload.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);

        AtomicBoolean callbackCalled = new AtomicBoolean(false);
        ResponseEntity<?> okDelete = imageService.handleImageDelete(
                "yoshi.png", "images/players", List::of, () -> callbackCalled.set(true));
        assertThat(okDelete.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(callbackCalled).isTrue();

        ResponseEntity<?> notFoundDelete = imageService.handleImageDelete(
                "yoshi.png", "images/players", List::of, null);
        assertThat(notFoundDelete.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);

        ResponseEntity<?> badDelete = imageService.handleImageDelete(
                "../yoshi.png", "images/players", List::of, null);
        assertThat(badDelete.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void saveImage_compressesLargePngAndJpegWhenAboveTargetSize() throws IOException {
        ImageUploadProperties strictProps = new ImageUploadProperties();
        strictProps.setMaxSizeMb(1);
        strictProps.setCompressionThresholdMb(0);
        strictProps.setTargetSizeMb(0);
        ImageService compressingService = new ImageService(strictProps);

        java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(
                SAMPLE_IMAGE_DIMENSION, SAMPLE_IMAGE_DIMENSION, java.awt.image.BufferedImage.TYPE_INT_RGB);
        java.io.ByteArrayOutputStream pngOut = new java.io.ByteArrayOutputStream();
        javax.imageio.ImageIO.write(img, "png", pngOut);
        MockMultipartFile pngFile = new MockMultipartFile(
                "file", "big.png", "image/png", pngOut.toByteArray());

        String savedPng = compressingService.saveImage(pngFile, "images/players");
        assertThat(savedPng).isEqualTo("big.png");
        assertThat(Files.exists(tempDir.resolve("images/players/big.png"))).isTrue();

        java.io.ByteArrayOutputStream jpgOut = new java.io.ByteArrayOutputStream();
        javax.imageio.ImageIO.write(img, "jpg", jpgOut);
        MockMultipartFile jpgFile = new MockMultipartFile(
                "file", "big.jpg", "image/jpeg", jpgOut.toByteArray());

        String savedJpg = compressingService.saveImage(jpgFile, "images/players");
        assertThat(savedJpg).isEqualTo("big.jpg");
        assertThat(Files.exists(tempDir.resolve("images/players/big.jpg"))).isTrue();
    }
}

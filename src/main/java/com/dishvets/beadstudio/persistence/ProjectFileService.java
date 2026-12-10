package com.dishvets.beadstudio.persistence;

import com.dishvets.beadstudio.model.BeadProject;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

/**
 * Reads and writes `.beadproj` archives (standard ZIP containing `project.json` and `source.png`).
 */
public final class ProjectFileService {

    public static final String PROJECT_JSON_ENTRY = "project.json";
    public static final String SOURCE_IMAGE_ENTRY = "source.png";

    private final ObjectMapper mapper;

    /**
     * Creates a project file service with a configured Jackson {@link ObjectMapper}.
     */
    public ProjectFileService() {
        this.mapper = new ObjectMapper();
        this.mapper.registerModule(new JavaTimeModule());
        this.mapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        this.mapper.enable(SerializationFeature.INDENT_OUTPUT);
    }

    public record LoadedProject(BeadProject project, BufferedImage sourceImage) {
    }

    /**
     * Saves the project metadata and optional source raster image into a {@code .beadproj} ZIP archive.
     *
     * @param targetFile destination {@code .beadproj} file path
     * @param project project model to serialize into {@code project.json}
     * @param sourceImage optional source image written as {@code source.png}
     * @throws IOException if writing the archive fails
     */
    public void save(Path targetFile, BeadProject project, BufferedImage sourceImage) throws IOException {
        if (project == null) {
            throw new IllegalArgumentException("Project must not be null");
        }
        project.setUpdatedAt(Instant.now());
        if (targetFile.getParent() != null) {
            Files.createDirectories(targetFile.getParent());
        }

        try (ZipOutputStream zos = new ZipOutputStream(Files.newOutputStream(targetFile))) {
            // 1. project.json
            zos.putNextEntry(new ZipEntry(PROJECT_JSON_ENTRY));
            byte[] jsonBytes = mapper.writeValueAsBytes(project);
            zos.write(jsonBytes);
            zos.closeEntry();

            // 2. source.png
            if (sourceImage != null) {
                zos.putNextEntry(new ZipEntry(SOURCE_IMAGE_ENTRY));
                ByteArrayOutputStream imgBytes = new ByteArrayOutputStream();
                ImageIO.write(sourceImage, "png", imgBytes);
                zos.write(imgBytes.toByteArray());
                zos.closeEntry();
            }
        }
    }

    /**
     * Loads a {@code .beadproj} ZIP archive, deserializing {@code project.json} and {@code source.png}.
     *
     * @param archiveFile path to the {@code .beadproj} archive
     * @return loaded project model and source image
     * @throws IOException if the archive is missing or malformed
     */
    public LoadedProject load(Path archiveFile) throws IOException {
        if (!Files.exists(archiveFile)) {
            throw new IOException("Project file does not exist: " + archiveFile);
        }

        BeadProject project = null;
        BufferedImage sourceImage = null;

        try (ZipFile zip = new ZipFile(archiveFile.toFile())) {
            ZipEntry jsonEntry = zip.getEntry(PROJECT_JSON_ENTRY);
            if (jsonEntry == null) {
                throw new IOException("Invalid .beadproj archive: missing " + PROJECT_JSON_ENTRY);
            }
            try (InputStream is = zip.getInputStream(jsonEntry)) {
                project = mapper.readValue(is, BeadProject.class);
            }

            ZipEntry imgEntry = zip.getEntry(SOURCE_IMAGE_ENTRY);
            if (imgEntry != null) {
                try (InputStream is = zip.getInputStream(imgEntry)) {
                    sourceImage = ImageIO.read(is);
                }
            }
        }

        if (project != null) {
            project.recalculateCounts();
        }
        return new LoadedProject(project, sourceImage);
    }
}

package com.gradeflow.repository;

import com.gradeflow.util.Formatters;

import java.io.IOException;
import java.io.Writer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Objects;
import java.util.Optional;

/**
 * Reads and writes one text file safely. All file I/O for JSON persistence goes
 * through this class.
 *
 * <p><strong>Atomic saves:</strong> new content is written to a temporary file
 * in the same folder, flushed to disk, and then moved over the original in a
 * single step. If the computer crashes or the disk fills up part-way through,
 * the previous file is still intact.</p>
 */
public final class JsonFileStore {

    private final Path file;

    public JsonFileStore(Path file) {
        this.file = Objects.requireNonNull(file, "file").toAbsolutePath().normalize();
    }

    public Path getFile() {
        return file;
    }

    public boolean exists() {
        return Files.exists(file);
    }

    /** The file's text, or empty if the file does not exist. */
    public Optional<String> read() throws IOException {
        if (!Files.exists(file)) {
            return Optional.empty();
        }
        return Optional.of(Files.readString(file, StandardCharsets.UTF_8));
    }

    /** Replaces the file's content atomically (see class comment). */
    public void writeAtomically(String content) throws IOException {
        Path folder = file.getParent();
        Files.createDirectories(folder);
        Path temp = Files.createTempFile(folder, file.getFileName().toString() + ".", ".tmp");
        try {
            try (Writer writer = Files.newBufferedWriter(temp, StandardCharsets.UTF_8)) {
                writer.write(content);
            }
            try (FileChannel channel = FileChannel.open(temp, StandardOpenOption.WRITE)) {
                channel.force(true);
            }
            try {
                Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    /**
     * Copies the current file into {@code backupFolder} with a timestamped name,
     * e.g. {@code students-before-reset-20261128-104512.json}.
     *
     * @return the backup's path, or empty if there was no file to back up
     */
    public Optional<Path> backupTo(Path backupFolder, String label) throws IOException {
        if (!Files.exists(file)) {
            return Optional.empty();
        }
        Files.createDirectories(backupFolder);
        String name = file.getFileName().toString();
        int dot = name.lastIndexOf('.');
        String stem = dot > 0 ? name.substring(0, dot) : name;
        String extension = dot > 0 ? name.substring(dot) : "";
        String stamp = Formatters.fileStamp(Instant.now(), ZoneId.systemDefault());
        Path target = backupFolder.resolve(stem + "-" + label + "-" + stamp + extension);
        int counter = 1;
        while (Files.exists(target)) {
            target = backupFolder.resolve(stem + "-" + label + "-" + stamp + "-" + counter++ + extension);
        }
        return Optional.of(Files.copy(file, target, StandardCopyOption.COPY_ATTRIBUTES));
    }
}

package com.example.library.service;

import com.example.library.exception.FileStorageException;
import com.example.library.exception.InvalidFileException;
import com.example.library.exception.ResourceNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.net.MalformedURLException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.UUID;

/**
 * Stores uploaded images physically on the local disk (directory {@code app.upload.dir}).
 * Only the generated file name is saved in the database.
 */
@Service
public class FileStorageService {

    private static final Logger log = LoggerFactory.getLogger(FileStorageService.class);

    private final Path uploadDir;

    public FileStorageService(@Value("${app.upload.dir:uploads}") String uploadDir) {
        this.uploadDir = Paths.get(uploadDir).toAbsolutePath().normalize();
        try {
            Files.createDirectories(this.uploadDir);
        } catch (IOException ex) {
            throw new FileStorageException("Could not create upload directory " + this.uploadDir, ex);
        }
    }

    /**
     * Validates that the file is a real JPEG/PNG/GIF/WEBP image (by its content, not only its name)
     * and writes it to the upload directory under a new unique name.
     *
     * @return the generated file name, e.g. {@code 3f2a...e1.png}
     */
    public String store(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new InvalidFileException("Please choose a non-empty image file");
        }
        String extension = detectImageExtension(file);
        String storedName = UUID.randomUUID() + "." + extension;
        Path target = uploadDir.resolve(storedName).normalize();
        try (InputStream in = file.getInputStream()) {
            Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ex) {
            throw new FileStorageException("Failed to store file " + file.getOriginalFilename(), ex);
        }
        log.info("Stored uploaded file '{}' as {}", file.getOriginalFilename(), target);
        return storedName;
    }

    public Resource load(String fileName) {
        Path file = resolveSafely(fileName);
        if (!Files.isReadable(file)) {
            throw new ResourceNotFoundException("File not found: " + fileName);
        }
        try {
            return new UrlResource(file.toUri());
        } catch (MalformedURLException ex) {
            throw new FileStorageException("Could not read file " + fileName, ex);
        }
    }

    public boolean exists(String fileName) {
        return fileName != null && Files.exists(resolveSafely(fileName));
    }

    public void delete(String fileName) {
        if (fileName == null || fileName.isBlank()) {
            return;
        }
        try {
            Files.deleteIfExists(resolveSafely(fileName));
        } catch (IOException ex) {
            log.warn("Could not delete file {}", fileName, ex);
        }
    }

    /** Deletes the file only once the surrounding database transaction has committed. */
    public void deleteAfterCommit(String fileName) {
        if (fileName == null) {
            return;
        }
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            delete(fileName);
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                delete(fileName);
            }
        });
    }

    /** Removes a freshly stored file again if the surrounding database transaction rolls back. */
    public void deleteOnRollback(String fileName) {
        if (fileName == null || !TransactionSynchronizationManager.isSynchronizationActive()) {
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status == STATUS_ROLLED_BACK) {
                    delete(fileName);
                }
            }
        });
    }

    public Path getUploadDir() {
        return uploadDir;
    }

    private Path resolveSafely(String fileName) {
        Path resolved = uploadDir.resolve(fileName).normalize();
        if (!uploadDir.equals(resolved.getParent())) {
            throw new InvalidFileException("Invalid file name: " + fileName);
        }
        return resolved;
    }

    /** Reads the first bytes ("magic number") of the file to find out which image format it really is. */
    private String detectImageExtension(MultipartFile file) {
        byte[] header = new byte[12];
        int read;
        try (InputStream in = file.getInputStream()) {
            read = in.readNBytes(header, 0, header.length);
        } catch (IOException ex) {
            throw new FileStorageException("Could not read uploaded file", ex);
        }
        if (read >= 3 && (header[0] & 0xFF) == 0xFF && (header[1] & 0xFF) == 0xD8 && (header[2] & 0xFF) == 0xFF) {
            return "jpg";
        }
        if (read >= 8 && (header[0] & 0xFF) == 0x89 && header[1] == 'P' && header[2] == 'N' && header[3] == 'G') {
            return "png";
        }
        if (read >= 6 && header[0] == 'G' && header[1] == 'I' && header[2] == 'F' && header[3] == '8') {
            return "gif";
        }
        if (read >= 12 && header[0] == 'R' && header[1] == 'I' && header[2] == 'F' && header[3] == 'F'
                && header[8] == 'W' && header[9] == 'E' && header[10] == 'B' && header[11] == 'P') {
            return "webp";
        }
        throw new InvalidFileException("Only JPEG, PNG, GIF or WEBP images are allowed");
    }
}

package com.campussphere.service.impl;

import com.campussphere.exception.BusinessValidationException;
import com.campussphere.exception.ResourceNotFoundException;
import com.campussphere.service.FileStorageService;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.net.MalformedURLException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Set;
import java.util.UUID;

@Service
public class FileStorageServiceImpl implements FileStorageService {

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("jpg", "jpeg", "png", "webp");
    private static final Set<String> ALLOWED_CONTENT_TYPES = Set.of("image/jpeg", "image/png", "image/webp");
    private static final int MAX_DIMENSION_PX = 4096;

    @Value("${app.upload.dir:./uploads}")
    private String uploadDir;

    @Value("${app.upload.max-file-size-bytes:5242880}")
    private long maxFileSizeBytes;

    private Path rootLocation;

    @PostConstruct
    public void init() {
        this.rootLocation = Paths.get(uploadDir).toAbsolutePath().normalize();
        try {
            Files.createDirectories(this.rootLocation);
            Files.createDirectories(this.rootLocation.resolve("clubs"));
            Files.createDirectories(this.rootLocation.resolve("events"));
        } catch (IOException ex) {
            throw new IllegalStateException("Could not initialize upload directories", ex);
        }
    }

    @Override
    public String storeImage(MultipartFile file, String subDirectory) {
        if (file == null || file.isEmpty()) {
            return null;
        }
        if (file.getSize() > maxFileSizeBytes) {
            throw new BusinessValidationException("Uploaded image exceeds the maximum size limit of 5 MB.");
        }

        String contentType = file.getContentType();
        if (contentType == null || !ALLOWED_CONTENT_TYPES.contains(contentType.toLowerCase())) {
            throw new BusinessValidationException("Unsupported image MIME type. Allowed types: JPEG, PNG, WebP.");
        }

        String originalName = file.getOriginalFilename();
        String ext = extractExtension(originalName);
        if (!ALLOWED_EXTENSIONS.contains(ext)) {
            throw new BusinessValidationException("Unsupported file extension. Allowed extensions: .jpg, .jpeg, .png, .webp.");
        }

        String safeSubDir = sanitizeSubDir(subDirectory);
        validateImageBinary(file, ext);

        String generatedFilename = UUID.randomUUID() + "." + ext;
        Path targetDir = rootLocation.resolve(safeSubDir).normalize();
        if (!targetDir.startsWith(rootLocation)) {
            throw new BusinessValidationException("Invalid storage directory.");
        }

        try {
            Files.createDirectories(targetDir);
            Path destinationFile = targetDir.resolve(generatedFilename).normalize();
            if (!destinationFile.startsWith(targetDir)) {
                throw new BusinessValidationException("Invalid destination path.");
            }
            try (InputStream in = file.getInputStream()) {
                Files.copy(in, destinationFile, StandardCopyOption.REPLACE_EXISTING);
            }
            return safeSubDir + "/" + generatedFilename;
        } catch (IOException ex) {
            throw new BusinessValidationException("Failed to store uploaded image: " + ex.getMessage());
        }
    }

    @Override
    public Resource loadAsResource(String relativePath) {
        if (relativePath == null || relativePath.isBlank()) {
            throw new ResourceNotFoundException("File not found.");
        }
        Path file = rootLocation.resolve(relativePath).normalize();
        if (!file.startsWith(rootLocation) || !Files.exists(file) || !Files.isRegularFile(file)) {
            throw new ResourceNotFoundException("File not found.");
        }
        try {
            return new UrlResource(file.toUri());
        } catch (MalformedURLException ex) {
            throw new ResourceNotFoundException("Invalid file path.");
        }
    }

    @Override
    public void deleteIfExists(String relativePath) {
        if (relativePath == null || relativePath.isBlank()) {
            return;
        }
        Path file = rootLocation.resolve(relativePath).normalize();
        if (file.startsWith(rootLocation)) {
            try {
                Files.deleteIfExists(file);
            } catch (IOException ignored) {
            }
        }
    }

    private void validateImageBinary(MultipartFile file, String ext) {
        // WebP may not have a built-in ImageIO reader on all JDKs, check magic bytes for WebP and ImageIO for JPEG/PNG
        try (InputStream in = file.getInputStream()) {
            byte[] header = in.readNBytes(12);
            if ("webp".equals(ext)) {
                boolean validWebp = header.length >= 12
                        && header[0] == 'R' && header[1] == 'I' && header[2] == 'F' && header[3] == 'F'
                        && header[8] == 'W' && header[9] == 'E' && header[10] == 'B' && header[11] == 'P';
                if (!validWebp) {
                    throw new BusinessValidationException("Invalid WebP image file.");
                }
                return;
            }
        } catch (IOException ex) {
            throw new BusinessValidationException("Unable to inspect uploaded image.");
        }

        try (InputStream in = file.getInputStream()) {
            BufferedImage image = ImageIO.read(in);
            if (image == null) {
                throw new BusinessValidationException("Uploaded file is not a valid image.");
            }
            if (image.getWidth() > MAX_DIMENSION_PX || image.getHeight() > MAX_DIMENSION_PX) {
                throw new BusinessValidationException("Image dimensions must not exceed 4096x4096 pixels.");
            }
        } catch (IOException ex) {
            throw new BusinessValidationException("Unable to validate uploaded image dimensions.");
        }
    }

    private String extractExtension(String filename) {
        if (filename == null) {
            return "";
        }
        int dot = filename.lastIndexOf('.');
        if (dot < 0 || dot == filename.length() - 1) {
            return "";
        }
        return filename.substring(dot + 1).toLowerCase();
    }

    private String sanitizeSubDir(String subDirectory) {
        if ("clubs".equals(subDirectory) || "events".equals(subDirectory)) {
            return subDirectory;
        }
        return "misc";
    }
}

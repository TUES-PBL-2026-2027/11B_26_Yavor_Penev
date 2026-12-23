package com.yavor.server.auth.internal.service;

import com.yavor.server.auth.api.ProfilePicture;
import com.yavor.server.exception.custom.FileTooLargeException;
import com.yavor.server.exception.custom.InvalidMediaTypeException;
import com.yavor.server.exception.custom.InvalidRequestException;
import com.yavor.server.exception.custom.MediaStorageException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.unit.DataSize;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.MemoryCacheImageInputStream;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Iterator;
import java.util.Locale;
import java.util.UUID;

@Service
public class AvatarStorageService {

    private static final Logger logger = LoggerFactory.getLogger(AvatarStorageService.class);
    private static final int MAX_INPUT_DIMENSION = 4096;
    private static final int MAX_AVATAR_DIMENSION = 1024;
    private static final String DEFAULT_AVATAR = "images/default-avatar.svg";
    private static final String AVATAR_FILENAME_PATTERN = "[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\\.png";

    private final Path avatarDirectory;
    private final long maxFileSize;

    public AvatarStorageService(
            @Value("${media.storage.path}") String storagePath,
            @Value("${spring.servlet.multipart.max-file-size}") String maxFileSize
    ) {
        this.avatarDirectory = Path.of(storagePath).toAbsolutePath().normalize().resolve("avatars");
        this.maxFileSize = DataSize.parse(maxFileSize).toBytes();
    }

    public String storeAvatar(MultipartFile file) {
        if (file.isEmpty()) {
            throw new InvalidRequestException("Profile picture is empty");
        }

        if (file.getSize() > maxFileSize) {
            throw new FileTooLargeException("Profile picture exceeds the maximum file size");
        }

        BufferedImage image = resizeImage(readImage(file));
        String fileName = UUID.randomUUID() + ".png";
        Path target = resolveAvatarPath(fileName);
        boolean created = false;

        try {
            Files.createDirectories(avatarDirectory);

            try (OutputStream output = Files.newOutputStream(target, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE)) {
                created = true;
                if (!ImageIO.write(image, "png", output)) {
                    throw new IOException("PNG encoder is unavailable");
                }
            }
        } catch (IOException exception) {
            if (created) {
                deleteAvatar(fileName);
            }
            throw new MediaStorageException("Could not store profile picture", exception);
        }

        return fileName;
    }

    public ProfilePicture readAvatar(String fileName) {
        try {
            if (fileName == null) {
                ClassPathResource resource = new ClassPathResource(DEFAULT_AVATAR);

                try (InputStream input = resource.getInputStream()) {
                    return new ProfilePicture(input.readAllBytes(), "image/svg+xml");
                }
            }

            return new ProfilePicture(Files.readAllBytes(resolveAvatarPath(fileName)), MediaType.IMAGE_PNG_VALUE);
        } catch (IOException exception) {
            throw new MediaStorageException("Could not read profile picture", exception);
        }
    }

    public void deleteAvatar(String fileName) {
        if (fileName == null) {
            return;
        }

        try {
            Files.deleteIfExists(resolveAvatarPath(fileName));
        } catch (IOException exception) {
            logger.warn("Could not delete profile picture", exception);
        }
    }

    private BufferedImage readImage(MultipartFile file) {
        try (InputStream input = file.getInputStream(); MemoryCacheImageInputStream imageInput = new MemoryCacheImageInputStream(input)) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(imageInput);

            if (!readers.hasNext()) {
                throw new InvalidMediaTypeException("Only PNG and JPEG profile pictures are supported");
            }

            ImageReader reader = readers.next();

            try {
                reader.setInput(imageInput, true, true);
                String format = reader.getFormatName().toLowerCase(Locale.ROOT);

                if (!format.equals("png") && !format.equals("jpeg")) {
                    throw new InvalidMediaTypeException("Only PNG and JPEG profile pictures are supported");
                }

                if (reader.getWidth(0) > MAX_INPUT_DIMENSION || reader.getHeight(0) > MAX_INPUT_DIMENSION) {
                    throw new InvalidRequestException("Profile picture dimensions must not exceed 4096 x 4096 pixels");
                }

                return reader.read(0);
            } finally {
                reader.dispose();
            }
        } catch (IOException exception) {
            throw new InvalidRequestException("Invalid profile picture");
        }
    }

    private BufferedImage resizeImage(BufferedImage image) {
        double scale = Math.min(1.0, (double) MAX_AVATAR_DIMENSION / Math.max(image.getWidth(), image.getHeight()));
        int width = Math.max(1, (int) Math.round(image.getWidth() * scale));
        int height = Math.max(1, (int) Math.round(image.getHeight() * scale));
        BufferedImage resized = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = resized.createGraphics();

        try {
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            graphics.drawImage(image, 0, 0, width, height, null);
        } finally {
            graphics.dispose();
        }

        return resized;
    }

    private Path resolveAvatarPath(String fileName) {
        if (!fileName.matches(AVATAR_FILENAME_PATTERN)) {
            throw new MediaStorageException("Invalid profile picture path", new IllegalArgumentException("Invalid avatar filename"));
        }

        return avatarDirectory.resolve(fileName);
    }
}

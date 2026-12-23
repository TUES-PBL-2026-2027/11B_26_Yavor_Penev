package com.yavor.server.auth.internal.service;

import com.yavor.server.exception.custom.FileTooLargeException;
import com.yavor.server.exception.custom.InvalidRequestException;
import com.yavor.server.exception.custom.InvalidMediaTypeException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AvatarStorageServiceTests {

    @TempDir
    Path storageDirectory;

    @Test
    void rejectsEmptyAndOversizedFiles() {
        AvatarStorageService service = new AvatarStorageService(storageDirectory.toString(), "10B");
        MockMultipartFile emptyFile = new MockMultipartFile("file", new byte[0]);
        MockMultipartFile largeFile = new MockMultipartFile("file", new byte[11]);

        assertThrows(InvalidRequestException.class, () -> service.storeAvatar(emptyFile));
        assertThrows(FileTooLargeException.class, () -> service.storeAvatar(largeFile));
    }

    @Test
    void rejectsSvgUploadsAndExcessiveDimensions() throws Exception {
        AvatarStorageService service = new AvatarStorageService(storageDirectory.toString(), "5MB");
        MockMultipartFile svgFile = new MockMultipartFile("file", "avatar.svg", "image/svg+xml", "<svg/>".getBytes());

        assertThrows(InvalidMediaTypeException.class, () -> service.storeAvatar(svgFile));
        assertThrows(InvalidRequestException.class, () -> service.storeAvatar(imageFile(4097, 1)));
    }

    @Test
    void shrinksLargeImageWhilePreservingAspectRatio() throws Exception {
        AvatarStorageService service = new AvatarStorageService(storageDirectory.toString(), "5MB");

        String fileName = service.storeAvatar(imageFile(2000, 1000));
        BufferedImage image = ImageIO.read(new ByteArrayInputStream(service.readAvatar(fileName).content()));

        assertThat(image.getWidth()).isEqualTo(1024);
        assertThat(image.getHeight()).isEqualTo(512);
    }

    private MockMultipartFile imageFile(int width, int height) throws Exception {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ImageIO.write(image, "png", output);

        return new MockMultipartFile("file", "avatar.png", "image/png", output.toByteArray());
    }
}

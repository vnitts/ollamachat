package com.example.ollma.service;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ImageAttachmentValidatorTests {

    @Test
    void acceptsSupportedImageSignatures() throws Exception {
        assertEquals("image/png", ImageAttachmentValidator.validate(
                new MockMultipartFile("file", "image.png", "image/png",
                        new byte[]{(byte) 0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a})).contentType());
        assertEquals("image/jpeg", ImageAttachmentValidator.validate(
                new MockMultipartFile("file", "image.jpg", "image/jpeg",
                        new byte[]{(byte) 0xff, (byte) 0xd8, (byte) 0xff})).contentType());
        assertEquals("image/webp", ImageAttachmentValidator.validate(
                new MockMultipartFile("file", "image.webp", "image/webp",
                        new byte[]{'R', 'I', 'F', 'F', 0, 0, 0, 0, 'W', 'E', 'B', 'P'})).contentType());
    }

    @Test
    void rejectsUnsupportedOrMismatchedImageSignatures() {
        MockMultipartFile mismatch = new MockMultipartFile(
                "file", "image.png", "image/png", new byte[]{(byte) 0xff, (byte) 0xd8, (byte) 0xff});
        assertThrows(ResponseStatusException.class, () -> ImageAttachmentValidator.validate(mismatch));

        MockMultipartFile unsupported = new MockMultipartFile(
                "file", "image.gif", "image/gif", new byte[]{'G', 'I', 'F'});
        assertThrows(ResponseStatusException.class, () -> ImageAttachmentValidator.validate(unsupported));
    }

    @Test
    void rejectsImagesOverTenMegabytes() {
        byte[] oversized = new byte[10 * 1024 * 1024 + 1];
        oversized[0] = (byte) 0x89;
        oversized[1] = 0x50;
        oversized[2] = 0x4e;
        oversized[3] = 0x47;
        oversized[4] = 0x0d;
        oversized[5] = 0x0a;
        oversized[6] = 0x1a;
        oversized[7] = 0x0a;
        MockMultipartFile image = new MockMultipartFile("file", "large.png", "image/png", oversized);
        assertThrows(ResponseStatusException.class, () -> ImageAttachmentValidator.validate(image));
    }
}

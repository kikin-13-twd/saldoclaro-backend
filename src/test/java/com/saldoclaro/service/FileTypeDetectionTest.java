package com.saldoclaro.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class FileTypeDetectionTest {

    @Test
    void detectaJpegPngYWebp() {
        assertThat(FileService.detectType(new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0})[0]).isEqualTo("image/jpeg");
        assertThat(FileService.detectType(new byte[]{(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A})[0]).isEqualTo("image/png");
        assertThat(FileService.detectType("RIFF1234WEBP".getBytes())[0]).isEqualTo("image/webp");
    }

    @Test
    void rechazaCualquierOtraCosa() {
        assertThat(FileService.detectType("<?php echo 1; ?>".getBytes())).isNull();
        assertThat(FileService.detectType(new byte[]{1, 2})).isNull();
    }
}

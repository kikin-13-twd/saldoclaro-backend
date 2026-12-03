package com.saldoclaro.service;

import com.saldoclaro.config.AppProperties;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

/** Guarda los archivos en disco. Para producción se puede cambiar por S3/Cloud Storage sin tocar el resto. */
@Component
public class FileStorage {

    private final Path root;

    public FileStorage(AppProperties props) throws IOException {
        this.root = Path.of(props.storage().dir()).toAbsolutePath().normalize();
        Files.createDirectories(root);
    }

    public String save(String fileName, byte[] data) throws IOException {
        Files.write(root.resolve(fileName), data, StandardOpenOption.CREATE_NEW);
        return fileName;
    }

    public Resource load(String fileName) {
        Path path = root.resolve(fileName).normalize();
        if (!path.startsWith(root)) {
            throw new IllegalArgumentException("Ruta inválida");
        }
        return new FileSystemResource(path);
    }
}

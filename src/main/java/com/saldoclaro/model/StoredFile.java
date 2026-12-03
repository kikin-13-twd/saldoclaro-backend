package com.saldoclaro.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "files")
@Getter @Setter @NoArgsConstructor
public class StoredFile {
    @Id
    private UUID id;
    private UUID uploaderId;
    @Enumerated(EnumType.STRING)
    private FileKind kind;
    private String contentType;
    private long sizeBytes;
    private String storagePath;
    @Enumerated(EnumType.STRING)
    private FileTarget targetType;
    private UUID targetId;
    private Instant createdAt = Instant.now();
}

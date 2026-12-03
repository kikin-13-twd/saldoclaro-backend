package com.saldoclaro.controller;

import com.saldoclaro.dto.Responses.FileResponse;
import com.saldoclaro.model.FileKind;
import com.saldoclaro.security.AuthUser;
import com.saldoclaro.service.FileService;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.Duration;
import java.util.UUID;

@RestController
@RequestMapping("/api/files")
public class FileController {

    private final FileService fileService;

    public FileController(FileService fileService) {
        this.fileService = fileService;
    }

    /** Sube una foto o firma (multipart: "file" y, opcional, "kind" = PHOTO o SIGNATURE). */
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public FileResponse upload(@AuthenticationPrincipal AuthUser me,
                               @RequestParam("file") MultipartFile file,
                               @RequestParam(value = "kind", defaultValue = "PHOTO") FileKind kind) {
        return fileService.upload(me, file, kind);
    }

    @GetMapping("/{id}")
    public ResponseEntity<Resource> download(@AuthenticationPrincipal AuthUser me, @PathVariable UUID id) {
        FileService.FileContent content = fileService.load(me, id);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(content.contentType()))
                .cacheControl(CacheControl.maxAge(Duration.ofDays(1)).cachePrivate())
                .header("X-Content-Type-Options", "nosniff")
                .body(content.resource());
    }
}

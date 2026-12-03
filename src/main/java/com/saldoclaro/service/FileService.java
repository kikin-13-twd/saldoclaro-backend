package com.saldoclaro.service;

import com.saldoclaro.config.AppProperties;
import com.saldoclaro.dto.Responses.FileResponse;
import com.saldoclaro.exception.BadRequestException;
import com.saldoclaro.exception.NotFoundException;
import com.saldoclaro.model.*;
import com.saldoclaro.repository.DebtRepository;
import com.saldoclaro.repository.DebtorRepository;
import com.saldoclaro.repository.FileRepository;
import com.saldoclaro.repository.PaymentRepository;
import com.saldoclaro.security.AuthUser;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.UUID;

@Service
public class FileService {

    public record FileContent(Resource resource, String contentType) {}

    private final FileRepository files;
    private final DebtorRepository debtors;
    private final DebtRepository debts;
    private final PaymentRepository payments;
    private final FileStorage storage;
    private final long maxBytes;

    public FileService(FileRepository files, DebtorRepository debtors, DebtRepository debts,
                       PaymentRepository payments, FileStorage storage, AppProperties props) {
        this.files = files;
        this.debtors = debtors;
        this.debts = debts;
        this.payments = payments;
        this.storage = storage;
        this.maxBytes = props.storage().maxBytes();
    }

    @Transactional
    public FileResponse upload(AuthUser me, MultipartFile file, FileKind kind) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Selecciona una foto");
        }
        if (file.getSize() > maxBytes) {
            throw new BadRequestException("La foto es demasiado grande (máximo 5 MB)");
        }
        byte[] data;
        try {
            data = file.getBytes();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        // Se detecta el tipo por el contenido real, no por lo que diga el celular
        String[] type = detectType(data);
        if (type == null) {
            throw new BadRequestException("Solo se aceptan imágenes JPG, PNG o WebP");
        }
        UUID id = UUID.randomUUID();
        String path;
        try {
            path = storage.save(id + "." + type[1], data);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        StoredFile f = new StoredFile();
        f.setId(id);
        f.setUploaderId(me.id());
        f.setKind(kind);
        f.setContentType(type[0]);
        f.setSizeBytes(data.length);
        f.setStoragePath(path);
        files.save(f);
        return new FileResponse(id.toString(), "/api/files/" + id);
    }

    @Transactional(readOnly = true)
    public FileContent load(AuthUser me, UUID id) {
        StoredFile f = files.findById(id).orElseThrow(() -> new NotFoundException("No encontramos ese archivo"));
        if (!canAccess(me.id(), f)) {
            throw new NotFoundException("No encontramos ese archivo");
        }
        Resource resource = storage.load(f.getStoragePath());
        if (!resource.exists()) {
            throw new NotFoundException("No encontramos ese archivo");
        }
        return new FileContent(resource, f.getContentType());
    }

    /**
     * Quién puede ver un archivo: quien lo subió; el cobrador dueño del deudor; y, para archivos de un préstamo
     * o de un pago, también el deudor ligado. Las fotos del expediente del deudor son solo del cobrador.
     */
    private boolean canAccess(UUID userId, StoredFile f) {
        if (f.getUploaderId().equals(userId)) {
            return true;
        }
        if (f.getTargetType() == null || f.getTargetId() == null) {
            return false;
        }
        UUID debtorId = switch (f.getTargetType()) {
            case DEBTOR -> f.getTargetId();
            case DEBT -> debts.findById(f.getTargetId()).map(Debt::getDebtorId).orElse(null);
            case PAYMENT -> payments.findById(f.getTargetId()).map(Payment::getDebtorId).orElse(null);
        };
        if (debtorId == null) {
            return false;
        }
        boolean debtorSideAllowed = f.getTargetType() != FileTarget.DEBTOR;
        return debtors.findById(debtorId)
                .map(d -> userId.equals(d.getCollectorId()) || (debtorSideAllowed && userId.equals(d.getUserId())))
                .orElse(false);
    }

    /** Regresa {tipo MIME, extensión} o null si no es JPG, PNG ni WebP. */
    static String[] detectType(byte[] d) {
        if (d.length >= 3 && (d[0] & 0xFF) == 0xFF && (d[1] & 0xFF) == 0xD8 && (d[2] & 0xFF) == 0xFF) {
            return new String[]{"image/jpeg", "jpg"};
        }
        if (d.length >= 8 && (d[0] & 0xFF) == 0x89 && d[1] == 'P' && d[2] == 'N' && d[3] == 'G') {
            return new String[]{"image/png", "png"};
        }
        if (d.length >= 12 && d[0] == 'R' && d[1] == 'I' && d[2] == 'F' && d[3] == 'F'
                && d[8] == 'W' && d[9] == 'E' && d[10] == 'B' && d[11] == 'P') {
            return new String[]{"image/webp", "webp"};
        }
        return null;
    }
}

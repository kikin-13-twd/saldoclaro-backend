package com.saldoclaro.service;

import com.saldoclaro.exception.BadRequestException;
import com.saldoclaro.model.FileKind;
import com.saldoclaro.model.FileTarget;
import com.saldoclaro.model.StoredFile;
import com.saldoclaro.repository.FileRepository;
import com.saldoclaro.security.AuthUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Liga archivos ya subidos (fotos, firma) a un deudor, préstamo o pago. */
@Service
public class AttachmentService {

    private final FileRepository files;

    public AttachmentService(FileRepository files) {
        this.files = files;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void link(AuthUser me, FileTarget target, UUID targetId, FileKind kind, Collection<UUID> fileIds) {
        if (fileIds == null || fileIds.isEmpty()) {
            return;
        }
        Set<UUID> ids = new LinkedHashSet<>(fileIds);
        List<StoredFile> found = files.findAllById(ids);
        if (found.size() != ids.size()) {
            throw new BadRequestException("Alguna foto no existe. Vuelve a subirla");
        }
        for (StoredFile f : found) {
            if (!f.getUploaderId().equals(me.id()) || f.getTargetId() != null || f.getKind() != kind) {
                throw new BadRequestException("Una de las fotos no es válida o ya fue usada. Vuelve a subirla");
            }
            f.setTargetType(target);
            f.setTargetId(targetId);
        }
        files.saveAll(found);
    }
}

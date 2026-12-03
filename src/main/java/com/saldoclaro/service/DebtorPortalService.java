package com.saldoclaro.service;

import com.saldoclaro.dto.Requests.DocumentsRequest;
import com.saldoclaro.dto.Requests.LinkRequest;
import com.saldoclaro.dto.Requests.RespondRequest;
import com.saldoclaro.dto.Responses.*;
import com.saldoclaro.exception.BadRequestException;
import com.saldoclaro.exception.ConflictException;
import com.saldoclaro.exception.NotFoundException;
import com.saldoclaro.model.*;
import com.saldoclaro.repository.DebtRepository;
import com.saldoclaro.repository.DebtorRepository;
import com.saldoclaro.repository.PaymentRepository;
import com.saldoclaro.repository.UserRepository;
import com.saldoclaro.security.AuthUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

/** Lado deudor: ve solo lo suyo, acepta o rechaza préstamos y vincula a otros cobradores. */
@Service
public class DebtorPortalService {

    private final DebtorRepository debtors;
    private final DebtRepository debts;
    private final PaymentRepository payments;
    private final UserRepository users;
    private final DebtorFactory debtorFactory;
    private final AttachmentService attachments;
    private final ResponseMapper mapper;

    public DebtorPortalService(DebtorRepository debtors, DebtRepository debts, PaymentRepository payments,
                               UserRepository users, DebtorFactory debtorFactory, AttachmentService attachments,
                               ResponseMapper mapper) {
        this.debtors = debtors;
        this.debts = debts;
        this.payments = payments;
        this.users = users;
        this.debtorFactory = debtorFactory;
        this.attachments = attachments;
        this.mapper = mapper;
    }

    /** Una cuenta por cada cobrador que le prestó (normalmente es una sola). */
    @Transactional(readOnly = true)
    public List<DebtorDetailResponse> accounts(AuthUser me) {
        return detailsFor(debtors.findByUserId(me.id()));
    }

    private List<DebtorDetailResponse> detailsFor(List<Debtor> ds) {
        if (ds.isEmpty()) {
            return List.of();
        }
        Map<UUID, String> names = ds.stream().collect(Collectors.toMap(Debtor::getId, Debtor::getName));
        Map<UUID, DebtorResponse> debtorResponses = mapper.debtorsById(ds, false);
        Map<String, List<DebtResponse>> debtsBy = mapper.debts(debts.findByDebtorIdIn(names.keySet()).stream()
                        .sorted(Comparator.comparing(Debt::getDueDate)).toList())
                .stream().collect(Collectors.groupingBy(DebtResponse::debtorId));
        Map<String, List<PaymentResponse>> paymentsBy = mapper.payments(payments.findByDebtorIdIn(names.keySet()).stream()
                        .sorted(Comparator.comparing(Payment::getPaidAt).reversed()).toList(), names)
                .stream().collect(Collectors.groupingBy(PaymentResponse::debtorId));

        return ds.stream().map(d -> new DebtorDetailResponse(
                debtorResponses.get(d.getId()),
                debtsBy.getOrDefault(d.getId().toString(), List.of()),
                paymentsBy.getOrDefault(d.getId().toString(), List.of()))).toList();
    }

    /** Liga la cuenta del deudor con otro cobrador (su código de cobrador); copia los datos de su ficha. */
    @Transactional
    public DebtorDetailResponse link(AuthUser me, LinkRequest req) {
        User user = users.findById(me.id()).orElseThrow(() -> new NotFoundException("No encontramos tu cuenta"));
        User collector = users.findByCollectorCode(req.collectorCode())
                .orElseThrow(() -> new BadRequestException("No encontramos a un cobrador con ese código"));
        Debtor base = debtors.findByUserId(me.id()).stream().min(Comparator.comparing(Debtor::getCreatedAt))
                .orElseThrow(() -> new BadRequestException("Tu cuenta no tiene datos de deudor"));
        Debtor d = debtorFactory.create(collector.getId(), user, base.getType(), base.getTradeName(),
                base.getAddress(), base.getNotes());
        return detailsFor(List.of(d)).get(0);
    }

    /**
     * El deudor acepta o rechaza un préstamo. Para aceptar debe dejar su firma o una foto como conformidad:
     * esa evidencia la pone el deudor, no el cobrador.
     */
    @Transactional
    public DebtResponse respond(AuthUser me, UUID debtId, RespondRequest req) {
        Debt debt = debts.findForUpdate(debtId).orElseThrow(() -> new NotFoundException("No encontramos este préstamo"));
        debtors.findByIdAndUserId(debt.getDebtorId(), me.id())
                .orElseThrow(() -> new NotFoundException("No encontramos este préstamo"));
        if (debt.getAcceptance() != AcceptanceStatus.PENDING) {
            throw new ConflictException("Este préstamo ya fue respondido");
        }
        boolean accept = req.accept();
        List<UUID> photos = req.proofPhotos() == null ? List.of() : req.proofPhotos();
        if (accept) {
            if (req.signatureFileId() == null && photos.isEmpty()) {
                throw new BadRequestException("Firma en pantalla o toma una foto para confirmar que aceptas");
            }
            if (req.signatureFileId() != null) {
                attachments.link(me, FileTarget.DEBT, debtId, FileKind.SIGNATURE, List.of(req.signatureFileId()));
            }
            attachments.link(me, FileTarget.DEBT, debtId, FileKind.PHOTO, photos);
        }
        debt.setAcceptance(accept ? AcceptanceStatus.ACCEPTED : AcceptanceStatus.REJECTED);
        debt.setAcceptedAt(Instant.now());
        debts.save(debt);
        return mapper.debts(List.of(debt)).get(0);
    }

    /** Liga las fotos de documentos del deudor (subidas con POST /api/files) a su ficha de deudor. */
    @Transactional
    public DebtorDetailResponse attachDocuments(AuthUser me, UUID debtorId, DocumentsRequest req) {
        Debtor debtor = debtors.findByIdAndUserId(debtorId, me.id())
                .orElseThrow(() -> new NotFoundException("No encontramos esa cuenta"));
        attachments.link(me, FileTarget.DEBTOR, debtorId, FileKind.PHOTO, req.photos());
        return detailsFor(List.of(debtor)).get(0);
    }
}

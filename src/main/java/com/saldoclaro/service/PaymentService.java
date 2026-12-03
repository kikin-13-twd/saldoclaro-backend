package com.saldoclaro.service;

import com.saldoclaro.dto.Requests.PaymentRequest;
import com.saldoclaro.dto.Requests.ReportPaymentRequest;
import com.saldoclaro.dto.Responses.PaymentResponse;
import com.saldoclaro.exception.BadRequestException;
import com.saldoclaro.exception.ConflictException;
import com.saldoclaro.exception.NotFoundException;
import com.saldoclaro.model.*;
import com.saldoclaro.repository.DebtRepository;
import com.saldoclaro.repository.DebtorRepository;
import com.saldoclaro.repository.PaymentRepository;
import com.saldoclaro.security.AuthUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Abonos: los registra el cobrador, los avisa el deudor y el cobrador los confirma o rechaza. */
@Service
public class PaymentService {

    private static final int MAX_PENDING_PER_DEBTOR = 10;

    private final DebtorRepository debtors;
    private final DebtRepository debts;
    private final PaymentRepository payments;
    private final AttachmentService attachments;
    private final ResponseMapper mapper;

    public PaymentService(DebtorRepository debtors, DebtRepository debts, PaymentRepository payments,
                          AttachmentService attachments, ResponseMapper mapper) {
        this.debtors = debtors;
        this.debts = debts;
        this.payments = payments;
        this.attachments = attachments;
        this.mapper = mapper;
    }

    private static String noteOr(String note, String fallback) {
        return note == null || note.isBlank() ? fallback : note.trim();
    }

    /** Descuenta el monto de las deudas abiertas (a una en específico, o primero la que vence antes). */
    private void applyToDebts(UUID debtorId, BigDecimal amount, UUID debtId) {
        List<Debt> open = debts.findByDebtorIdAndStatusAndAcceptanceNot(
                debtorId, DebtStatus.ACTIVE, AcceptanceStatus.REJECTED);
        if (debtId != null) {
            open = open.stream().filter(d -> d.getId().equals(debtId)).toList();
            if (open.isEmpty()) {
                throw new BadRequestException("Ese préstamo no existe o ya está pagado");
            }
        }
        PaymentAllocator.apply(open, amount);
        debts.saveAll(open);
    }

    /** El cobrador registra un abono recibido: queda COMPLETED y se descuenta al momento. */
    @Transactional
    public PaymentResponse register(AuthUser me, UUID debtorId, PaymentRequest req) {
        Debtor debtor = debtors.findByIdAndCollectorId(debtorId, me.id())
                .orElseThrow(() -> new NotFoundException("No encontramos a ese deudor"));
        Instant now = Instant.now();
        Instant paidAt = req.dateMillis() == null ? now : Instant.ofEpochMilli(req.dateMillis());
        if (paidAt.isAfter(now.plus(1, ChronoUnit.DAYS))) {
            throw new BadRequestException("La fecha del abono no puede ser futura");
        }
        applyToDebts(debtorId, req.amount(), req.debtId());

        Payment p = new Payment();
        p.setDebtorId(debtorId);
        p.setDebtId(req.debtId());
        p.setAmount(req.amount());
        p.setMethod(req.method());
        p.setPaidAt(paidAt);
        p.setStatus(PaymentStatus.COMPLETED);
        p.setNote(noteOr(req.note(), "Abono recibido"));
        payments.save(p);
        attachments.link(me, FileTarget.PAYMENT, p.getId(), FileKind.PHOTO, req.photos());
        return mapper.payments(List.of(p), Map.of(debtorId, debtor.getName())).get(0);
    }

    /** El deudor avisa que pagó: queda PENDING y NO descuenta nada hasta que el cobrador lo confirme. */
    @Transactional
    public PaymentResponse report(AuthUser me, UUID debtorId, ReportPaymentRequest req) {
        Debtor debtor = debtors.findByIdAndUserId(debtorId, me.id())
                .orElseThrow(() -> new NotFoundException("No encontramos esa cuenta"));
        BigDecimal pending = PaymentAllocator.totalPending(
                debts.findByDebtorId(debtorId).stream().filter(Debt::isOpen).toList());
        // Lo que ya avisó y el cobrador aún no confirma también cuenta: si no, la suma de avisos podría superar
        // el saldo y el cobrador no podría confirmar el último.
        BigDecimal alreadyReported = payments.findByDebtorIdIn(List.of(debtorId)).stream()
                .filter(x -> x.getStatus() == PaymentStatus.PENDING)
                .map(Payment::getAmount)
                .reduce(Money.ZERO, BigDecimal::add);
        BigDecimal available = pending.subtract(alreadyReported).max(Money.ZERO);
        if (req.amount().compareTo(available) > 0) {
            String extra = alreadyReported.signum() > 0
                    ? " (ya tienes " + Money.format(alreadyReported) + " por confirmar)" : "";
            throw new BadRequestException("No puedes pagar más de lo que debes: " + Money.format(available) + extra);
        }
        if (payments.countByDebtorIdAndStatus(debtorId, PaymentStatus.PENDING) >= MAX_PENDING_PER_DEBTOR) {
            throw new BadRequestException("Tienes muchos pagos por confirmar. Espera a que tu cobrador los revise");
        }
        Payment p = new Payment();
        p.setDebtorId(debtorId);
        p.setAmount(req.amount());
        p.setMethod(req.method());
        p.setPaidAt(Instant.now());
        p.setStatus(PaymentStatus.PENDING);
        p.setNote(noteOr(req.note(), "Pago reportado por el deudor"));
        payments.save(p);
        attachments.link(me, FileTarget.PAYMENT, p.getId(), FileKind.PHOTO, req.photos());
        return mapper.payments(List.of(p), Map.of(debtorId, debtor.getName())).get(0);
    }

    /** El cobrador confirma o rechaza un pago reportado. Solo al confirmar se descuenta de la deuda. */
    @Transactional
    public PaymentResponse review(AuthUser me, UUID paymentId, boolean confirm) {
        Payment p = payments.findForUpdate(paymentId)
                .orElseThrow(() -> new NotFoundException("No encontramos ese pago"));
        Debtor debtor = debtors.findByIdAndCollectorId(p.getDebtorId(), me.id())
                .orElseThrow(() -> new NotFoundException("No encontramos ese pago"));
        if (p.getStatus() != PaymentStatus.PENDING) {
            throw new ConflictException("Este pago ya fue revisado");
        }
        if (confirm) {
            applyToDebts(p.getDebtorId(), p.getAmount(), p.getDebtId());
            p.setStatus(PaymentStatus.COMPLETED);
        } else {
            p.setStatus(PaymentStatus.CANCELED);
        }
        payments.save(p);
        return mapper.payments(List.of(p), Map.of(debtor.getId(), debtor.getName())).get(0);
    }
}

package com.saldoclaro.service;

import com.saldoclaro.dto.Requests.DebtRequest;
import com.saldoclaro.dto.Responses.*;
import com.saldoclaro.exception.BadRequestException;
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
import java.util.*;
import java.util.stream.Collectors;

/** Lado cobrador: lista de deudores guardados (ya ligados con su código) y préstamos. */
@Service
public class DebtorService {

    private final DebtorRepository debtors;
    private final DebtRepository debts;
    private final PaymentRepository payments;
    private final AttachmentService attachments;
    private final ResponseMapper mapper;

    public DebtorService(DebtorRepository debtors, DebtRepository debts, PaymentRepository payments,
                         AttachmentService attachments, ResponseMapper mapper) {
        this.debtors = debtors;
        this.debts = debts;
        this.payments = payments;
        this.attachments = attachments;
        this.mapper = mapper;
    }

    private static String nz(String s) {
        return s == null ? "" : s.trim();
    }

    private Debtor owned(AuthUser me, UUID debtorId) {
        return debtors.findByIdAndCollectorId(debtorId, me.id())
                .orElseThrow(() -> new NotFoundException("No encontramos a ese deudor"));
    }

    @Transactional(readOnly = true)
    public List<DebtorSummaryResponse> list(AuthUser me) {
        List<Debtor> list = debtors.findByCollectorId(me.id());
        if (list.isEmpty()) {
            return List.of();
        }
        Set<UUID> ids = list.stream().map(Debtor::getId).collect(Collectors.toSet());
        Map<UUID, List<Debt>> debtsByDebtor = debts.findByDebtorIdIn(ids).stream()
                .collect(Collectors.groupingBy(Debt::getDebtorId));
        Map<UUID, DebtorResponse> responses = mapper.debtorsById(list, true);
        Instant now = Instant.now();

        return list.stream().map(d -> {
            List<Debt> open = debtsByDebtor.getOrDefault(d.getId(), List.of()).stream().filter(Debt::isOpen).toList();
            BigDecimal pending = PaymentAllocator.totalPending(open);
            int overdue = (int) open.stream().filter(x -> x.isOverdue(now)).count();
            return new DebtorSummaryResponse(responses.get(d.getId()), pending, open.size(), overdue);
        }).sorted(Comparator.comparing(DebtorSummaryResponse::totalPending, Comparator.reverseOrder())).toList();
    }

    @Transactional(readOnly = true)
    public DebtorDetailResponse detail(AuthUser me, UUID debtorId) {
        Debtor d = owned(me, debtorId);
        List<Debt> ds = debts.findByDebtorId(debtorId).stream()
                .sorted(Comparator.comparing(Debt::getDueDate)).toList();
        List<Payment> ps = payments.findByDebtorIdIn(List.of(debtorId)).stream()
                .sorted(Comparator.comparing(Payment::getPaidAt).reversed()).toList();
        return new DebtorDetailResponse(
                mapper.debtorsById(List.of(d), true).get(debtorId),
                mapper.debts(ds),
                mapper.payments(ps, Map.of(debtorId, d.getName())));
    }

    /**
     * Registra un préstamo. Reglas: interés de 0 a 100 %, total = monto + interés y el abono inicial
     * (enganche) no puede ser mayor al total. El préstamo nace "por aceptar" por el deudor.
     * Ya no pide fotos del deudor: sus documentos los sube él mismo al crear su cuenta.
     */
    @Transactional
    public DebtResponse createDebt(AuthUser me, UUID debtorId, DebtRequest req) {
        Debtor debtor = owned(me, debtorId);
        BigDecimal interest = req.interestPercent() == null ? BigDecimal.ZERO : req.interestPercent();
        BigDecimal total = LoanCalculator.total(req.amount(), interest);
        BigDecimal down = req.downPayment() == null ? Money.ZERO : req.downPayment();
        if (down.compareTo(total) > 0) {
            throw new BadRequestException("El abono inicial no puede ser mayor al total (" + Money.format(total) + ")");
        }
        Instant now = Instant.now();
        BigDecimal remaining = total.subtract(down);

        Debt debt = new Debt();
        debt.setDebtorId(debtorId);
        debt.setConcept(req.concept().trim());
        debt.setOriginalAmount(total);
        debt.setRemainingAmount(remaining);
        debt.setDueDate(now.plus(req.termDays(), ChronoUnit.DAYS));
        debt.setStatus(remaining.signum() == 0 ? DebtStatus.PAID : DebtStatus.ACTIVE);
        debt.setFrequency(req.frequency() == null ? PaymentFrequency.ONCE : req.frequency());
        debt.setInterestPercent(interest);
        debt.setNotes(nz(req.notes()));
        debt.setAcceptance(AcceptanceStatus.PENDING);
        debt.setCreatedAt(now);
        debts.save(debt);

        if (down.signum() > 0) {
            Payment p = new Payment();
            p.setDebtorId(debtor.getId());
            p.setDebtId(debt.getId());
            p.setAmount(down);
            p.setMethod(PaymentMethod.CASH);
            p.setPaidAt(now);
            p.setStatus(PaymentStatus.COMPLETED);
            p.setNote("Abono inicial");
            payments.save(p);
        }
        return mapper.debts(List.of(debt)).get(0);
    }
}

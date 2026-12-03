package com.saldoclaro.service;

import com.saldoclaro.config.AppProperties;
import com.saldoclaro.dto.Responses.*;
import com.saldoclaro.model.*;
import com.saldoclaro.repository.DebtRepository;
import com.saldoclaro.repository.DebtorRepository;
import com.saldoclaro.repository.PaymentRepository;
import com.saldoclaro.security.AuthUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Pantalla de Cobros y estadísticas de la cuenta del cobrador. */
@Service
public class OverviewService {

    private static final int MAX_MOVEMENTS = 200;

    private final DebtorRepository debtors;
    private final DebtRepository debts;
    private final PaymentRepository payments;
    private final ResponseMapper mapper;
    private final ZoneId zone;

    public OverviewService(DebtorRepository debtors, DebtRepository debts, PaymentRepository payments,
                           ResponseMapper mapper, AppProperties props) {
        this.debtors = debtors;
        this.debts = debts;
        this.payments = payments;
        this.mapper = mapper;
        this.zone = ZoneId.of(props.zone());
    }

    private Instant startOfToday() {
        return LocalDate.now(zone).atStartOfDay(zone).toInstant();
    }

    private Instant startOfMonth() {
        return LocalDate.now(zone).withDayOfMonth(1).atStartOfDay(zone).toInstant();
    }

    private static BigDecimal sum(Collection<BigDecimal> values) {
        return values.stream().reduce(Money.ZERO, BigDecimal::add);
    }

    @Transactional(readOnly = true)
    public OverviewResponse overview(AuthUser me) {
        List<Debtor> ds = debtors.findByCollectorId(me.id());
        if (ds.isEmpty()) {
            return new OverviewResponse(Money.ZERO, Money.ZERO, Money.ZERO, List.of(), List.of(), List.of(), List.of());
        }
        Map<UUID, String> names = ds.stream().collect(Collectors.toMap(Debtor::getId, Debtor::getName));
        Set<UUID> ids = names.keySet();
        List<Debt> allDebts = debts.findByDebtorIdIn(ids);
        List<Payment> allPayments = payments.findByDebtorIdIn(ids);

        Instant now = Instant.now();
        Instant today = startOfToday();

        Map<String, DebtResponse> debtById = mapper.debts(allDebts).stream()
                .collect(Collectors.toMap(DebtResponse::id, Function.identity()));
        List<PaymentResponse> paymentResponses = mapper.payments(allPayments, names);
        Map<String, PaymentResponse> paymentById = paymentResponses.stream()
                .collect(Collectors.toMap(PaymentResponse::id, Function.identity()));

        List<MovementResponse> movements = new ArrayList<>();
        for (Debt d : allDebts) {
            PaymentStatus status = d.getAcceptance() == AcceptanceStatus.REJECTED ? PaymentStatus.CANCELED
                    : d.getStatus() == DebtStatus.PAID ? PaymentStatus.COMPLETED : PaymentStatus.PENDING;
            movements.add(new MovementResponse("L" + d.getId(), d.getDebtorId().toString(), names.get(d.getDebtorId()),
                    MovementKind.LOAN, d.getConcept(), d.getOriginalAmount(), ResponseMapper.millis(d.getCreatedAt()),
                    null, status, debtById.get(d.getId().toString()).proofPhotos()));
        }
        for (Payment p : allPayments) {
            movements.add(new MovementResponse("P" + p.getId(), p.getDebtorId().toString(), names.get(p.getDebtorId()),
                    MovementKind.PAYMENT, p.getNote(), p.getAmount(), ResponseMapper.millis(p.getPaidAt()),
                    p.getMethod(), p.getStatus(), paymentById.get(p.getId().toString()).photos()));
        }
        movements.sort(Comparator.comparingLong(MovementResponse::dateMillis).reversed());
        List<MovementResponse> latest = movements.stream().limit(MAX_MOVEMENTS).toList();

        // Avisos: el deudor aceptó o rechazó un préstamo en los últimos 7 días
        Instant weekAgo = now.minus(7, ChronoUnit.DAYS);
        List<LoanAlertResponse> alerts = allDebts.stream()
                .filter(d -> d.getAcceptance() != AcceptanceStatus.PENDING && d.getAcceptedAt() != null)
                .filter(d -> !d.getAcceptedAt().isBefore(weekAgo))
                .sorted(Comparator.comparing(Debt::getAcceptedAt).reversed())
                .limit(5)
                .map(d -> new LoanAlertResponse(d.getId().toString(), d.getDebtorId().toString(),
                        names.get(d.getDebtorId()), d.getOriginalAmount(),
                        d.getAcceptance() == AcceptanceStatus.ACCEPTED, ResponseMapper.millis(d.getAcceptedAt())))
                .toList();

        List<PaymentResponse> pending = paymentResponses.stream()
                .filter(p -> p.status() == PaymentStatus.PENDING)
                .sorted(Comparator.comparingLong(PaymentResponse::dateMillis).reversed())
                .toList();

        return new OverviewResponse(
                sum(allDebts.stream().filter(Debt::isOpen).map(Debt::getRemainingAmount).toList()),
                sum(allPayments.stream()
                        .filter(p -> p.getStatus() == PaymentStatus.COMPLETED && !p.getPaidAt().isBefore(today))
                        .map(Payment::getAmount).toList()),
                sum(allDebts.stream()
                        .filter(d -> d.getAcceptance() != AcceptanceStatus.REJECTED && !d.getCreatedAt().isBefore(today))
                        .map(Debt::getOriginalAmount).toList()),
                latest,
                latest.stream().flatMap(m -> m.photos().stream()).limit(8).toList(),
                pending,
                alerts);
    }

    @Transactional(readOnly = true)
    public StatsResponse stats(AuthUser me) {
        List<Debtor> ds = debtors.findByCollectorId(me.id());
        if (ds.isEmpty()) {
            return new StatsResponse(0, 0, Money.ZERO);
        }
        Set<UUID> ids = ds.stream().map(Debtor::getId).collect(Collectors.toSet());
        Instant now = Instant.now();
        Set<UUID> withOverdue = debts.findByDebtorIdIn(ids).stream()
                .filter(d -> d.isOverdue(now)).map(Debt::getDebtorId).collect(Collectors.toSet());
        Instant monthStart = startOfMonth();
        BigDecimal collected = sum(payments.findByDebtorIdIn(ids).stream()
                .filter(p -> p.getStatus() == PaymentStatus.COMPLETED && !p.getPaidAt().isBefore(monthStart))
                .map(Payment::getAmount).toList());
        return new StatsResponse(ds.size() - withOverdue.size(), ds.size(), collected);
    }
}

package com.saldoclaro.service;

import com.saldoclaro.dto.Responses.*;
import com.saldoclaro.model.*;
import com.saldoclaro.repository.FileRepository;
import com.saldoclaro.repository.UserRepository;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

/** Convierte entidades en respuestas. Carga fotos y cobradores en bloque para no hacer una consulta por fila. */
@Component
public class ResponseMapper {

    private final FileRepository files;
    private final UserRepository users;

    public ResponseMapper(FileRepository files, UserRepository users) {
        this.files = files;
        this.users = users;
    }

    static long millis(Instant instant) {
        return instant.toEpochMilli();
    }

    private static String url(StoredFile f) {
        return "/api/files/" + f.getId();
    }

    private Map<UUID, List<StoredFile>> filesFor(FileTarget target, Collection<UUID> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        return files.findByTargetTypeAndTargetIdIn(target, ids).stream()
                .sorted(Comparator.comparing(StoredFile::getCreatedAt))
                .collect(Collectors.groupingBy(StoredFile::getTargetId));
    }

    /**
     * @param forCollector true: el cobrador ve las fotos del expediente;
     *                     false: la vista del deudor no las incluye.
     */
    public Map<UUID, DebtorResponse> debtorsById(Collection<Debtor> list, boolean forCollector) {
        Set<UUID> debtorIds = list.stream().map(Debtor::getId).collect(Collectors.toSet());
        Map<UUID, List<StoredFile>> photos = forCollector ? filesFor(FileTarget.DEBTOR, debtorIds) : Map.of();
        Set<UUID> collectorIds = list.stream().map(Debtor::getCollectorId).collect(Collectors.toSet());
        Map<UUID, User> collectors = users.findAllById(collectorIds).stream()
                .collect(Collectors.toMap(User::getId, u -> u));

        Map<UUID, DebtorResponse> result = new LinkedHashMap<>();
        for (Debtor d : list) {
            User collector = collectors.get(d.getCollectorId());
            result.put(d.getId(), new DebtorResponse(
                    d.getId().toString(), d.getName(), d.getType(), d.getTradeName(), d.getPhone(),
                    d.getAddress(), d.getNotes(),
                    photos.getOrDefault(d.getId(), List.of()).stream().map(ResponseMapper::url).toList(),
                    d.isAccountActive(),
                    collector == null ? "" : collector.getName(),
                    collector == null ? "" : collector.getPhone()));
        }
        return result;
    }

    public List<DebtResponse> debts(Collection<Debt> list) {
        Map<UUID, List<StoredFile>> attached = filesFor(FileTarget.DEBT,
                list.stream().map(Debt::getId).collect(Collectors.toSet()));
        return list.stream().map(d -> {
            List<StoredFile> fs = attached.getOrDefault(d.getId(), List.of());
            String signature = fs.stream().filter(f -> f.getKind() == FileKind.SIGNATURE)
                    .map(ResponseMapper::url).findFirst().orElse(null);
            List<String> proofs = fs.stream().filter(f -> f.getKind() == FileKind.PHOTO)
                    .map(ResponseMapper::url).toList();
            return new DebtResponse(
                    d.getId().toString(), d.getDebtorId().toString(), d.getConcept(),
                    d.getOriginalAmount(), d.getRemainingAmount(), millis(d.getDueDate()), d.getStatus(),
                    millis(d.getCreatedAt()), d.getFrequency(), d.getInterestPercent(), d.getNotes(),
                    signature, proofs, d.getAcceptance(),
                    d.getAcceptedAt() == null ? null : millis(d.getAcceptedAt()));
        }).toList();
    }

    public List<PaymentResponse> payments(Collection<Payment> list, Map<UUID, String> debtorNames) {
        Map<UUID, List<StoredFile>> attached = filesFor(FileTarget.PAYMENT,
                list.stream().map(Payment::getId).collect(Collectors.toSet()));
        return list.stream().map(p -> new PaymentResponse(
                p.getId().toString(), p.getDebtorId().toString(),
                debtorNames.getOrDefault(p.getDebtorId(), "Deudor"),
                p.getDebtId() == null ? null : p.getDebtId().toString(),
                p.getAmount(), p.getMethod(), millis(p.getPaidAt()), p.getStatus(), p.getNote(),
                attached.getOrDefault(p.getId(), List.of()).stream().map(ResponseMapper::url).toList()
        )).toList();
    }
}

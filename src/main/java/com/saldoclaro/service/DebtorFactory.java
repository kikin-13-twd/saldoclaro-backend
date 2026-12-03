package com.saldoclaro.service;

import com.saldoclaro.exception.ConflictException;
import com.saldoclaro.model.Debtor;
import com.saldoclaro.model.DebtorType;
import com.saldoclaro.model.User;
import com.saldoclaro.repository.DebtorRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/** Crea la ficha de deudor que el cobrador ve en "Deudores guardados", a partir de la cuenta del propio deudor. */
@Component
public class DebtorFactory {

    private final DebtorRepository debtors;

    public DebtorFactory(DebtorRepository debtors) {
        this.debtors = debtors;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public Debtor create(UUID collectorId, User account, DebtorType type, String tradeName, String address, String notes) {
        if (debtors.existsByCollectorIdAndUserId(collectorId, account.getId())) {
            throw new ConflictException("Ya estás ligado a ese cobrador");
        }
        Debtor d = new Debtor();
        d.setCollectorId(collectorId);
        d.setUserId(account.getId());
        d.setName(account.getName());
        d.setPhone(account.getPhone());
        d.setType(type);
        d.setTradeName(tradeName == null ? "" : tradeName);
        d.setAddress(address == null ? "" : address);
        d.setNotes(notes == null ? "" : notes);
        return debtors.save(d);
    }
}

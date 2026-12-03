package com.saldoclaro.repository;

import com.saldoclaro.model.AcceptanceStatus;
import com.saldoclaro.model.Debt;
import com.saldoclaro.model.DebtStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DebtRepository extends JpaRepository<Debt, UUID> {
    List<Debt> findByDebtorIdIn(Collection<UUID> debtorIds);

    List<Debt> findByDebtorId(UUID debtorId);

    /** Deudas cobrables de un deudor, bloqueadas para que dos abonos simultáneos no se pisen. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    List<Debt> findByDebtorIdAndStatusAndAcceptanceNot(UUID debtorId, DebtStatus status, AcceptanceStatus acceptance);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select d from Debt d where d.id = :id")
    Optional<Debt> findForUpdate(@Param("id") UUID id);
}

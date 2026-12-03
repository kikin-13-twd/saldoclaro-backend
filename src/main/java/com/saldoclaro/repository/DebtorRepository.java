package com.saldoclaro.repository;

import com.saldoclaro.model.Debtor;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DebtorRepository extends JpaRepository<Debtor, UUID> {
    List<Debtor> findByCollectorId(UUID collectorId);

    List<Debtor> findByUserId(UUID userId);

    Optional<Debtor> findByIdAndCollectorId(UUID id, UUID collectorId);

    Optional<Debtor> findByIdAndUserId(UUID id, UUID userId);

    boolean existsByCollectorIdAndUserId(UUID collectorId, UUID userId);
}

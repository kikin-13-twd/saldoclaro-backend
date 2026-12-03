package com.saldoclaro.repository;

import com.saldoclaro.model.FileTarget;
import com.saldoclaro.model.StoredFile;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface FileRepository extends JpaRepository<StoredFile, UUID> {
    List<StoredFile> findByTargetTypeAndTargetIdIn(FileTarget targetType, Collection<UUID> targetIds);
}

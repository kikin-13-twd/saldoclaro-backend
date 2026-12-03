package com.saldoclaro.repository;

import com.saldoclaro.model.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends JpaRepository<User, UUID> {
    Optional<User> findByPhone(String phone);

    Optional<User> findByCollectorCode(String collectorCode);

    boolean existsByCollectorCode(String collectorCode);
}

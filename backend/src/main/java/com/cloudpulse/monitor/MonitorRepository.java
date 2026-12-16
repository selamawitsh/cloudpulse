package com.cloudpulse.monitor;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MonitorRepository extends JpaRepository<Monitor, UUID> {

    /** Always filtered by owner, so users can never reach each other's data (SR-03). */
    Optional<Monitor> findByIdAndUserId(UUID id, UUID userId);

    Page<Monitor> findByUserIdAndNameContainingIgnoreCase(UUID userId, String name, Pageable pageable);

    Page<Monitor> findByUserIdAndStatusAndNameContainingIgnoreCase(
            UUID userId, Monitor.Status status, String name, Pageable pageable);
}

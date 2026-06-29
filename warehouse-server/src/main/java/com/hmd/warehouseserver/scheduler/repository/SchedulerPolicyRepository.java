package com.hmd.warehouseserver.scheduler.repository;

import com.hmd.warehouseserver.scheduler.entity.SchedulerPolicy;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface SchedulerPolicyRepository extends JpaRepository<SchedulerPolicy, UUID> {

    Optional<SchedulerPolicy> findFirstByOrderByCreatedAtDesc();
}

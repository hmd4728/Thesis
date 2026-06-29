package com.hmd.warehouseserver.order.repository;

import com.hmd.warehouseserver.order.entity.Order;
import com.hmd.warehouseserver.order.entity.OrderStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface OrderRepository extends JpaRepository<Order, UUID> {

    @Override
    @EntityGraph(attributePaths = "orderLines")
    Optional<Order> findById(UUID id);

    @Override
    @EntityGraph(attributePaths = "orderLines")
    Page<Order> findAll(Pageable pageable);

    @EntityGraph(attributePaths = "orderLines")
    List<Order> findByStatus(OrderStatus status);

    @Query("SELECT o FROM WhOrder o WHERE o.wave.id = :waveId")
    List<Order> findByWaveId(@Param("waveId") UUID waveId);

    @Modifying
    @Query("UPDATE WhOrder o SET o.status = :status WHERE o.wave.id = :waveId")
    int updateStatusByWaveId(@Param("waveId") UUID waveId, @Param("status") OrderStatus status);
}

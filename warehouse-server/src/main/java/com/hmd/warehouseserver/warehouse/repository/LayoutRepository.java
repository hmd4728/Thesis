package com.hmd.warehouseserver.warehouse.repository;

import com.hmd.warehouseserver.warehouse.entity.Layout;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface LayoutRepository extends JpaRepository<Layout, UUID> {

    List<Layout> findAllByOrderByCreatedAtDesc();

    boolean existsByNameIgnoreCase(String name);
}

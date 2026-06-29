package com.hmd.warehouseserver.inventory.repository;

import com.hmd.warehouseserver.inventory.entity.Carton;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface CartonRepository extends JpaRepository<Carton, UUID> {

    List<Carton> findBySku(String sku);

    List<Carton> findBySkuAndLayoutId(String sku, UUID layoutId);

    List<Carton> findByLayoutId(UUID layoutId);

    Page<Carton> findAll(Pageable pageable);
}

package com.hmd.warehouseserver.warehouse.repository;

import com.hmd.warehouseserver.warehouse.entity.Block;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface BlockRepository extends JpaRepository<Block, UUID> {

    List<Block> findByLayoutIdOrderByBlockOrder(UUID layoutId);

    @Modifying
    @Query("DELETE FROM Block b WHERE b.layout.id = :layoutId")
    void deleteAllByLayoutId(@Param("layoutId") UUID layoutId);
}

package com.hmd.warehouseserver.wave.repository;

import com.hmd.warehouseserver.wave.entity.Wave;
import com.hmd.warehouseserver.wave.entity.WaveStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface WaveRepository extends JpaRepository<Wave, UUID> {

    List<Wave> findAllByOrderByCreatedAtDesc();

    @Query("""
            SELECT DISTINCT w
            FROM Wave w
            LEFT JOIN FETCH w.selectedVehicles
            ORDER BY w.createdAt DESC
            """)
    List<Wave> findAllWithSelectedVehiclesOrderByCreatedAtDesc();

    @Query("""
            SELECT w
            FROM Wave w
            LEFT JOIN FETCH w.selectedVehicles
            WHERE w.id = :id
            """)
    Optional<Wave> findWithSelectedVehiclesById(@Param("id") UUID id);

    @Modifying
    @Query("UPDATE Wave w SET w.status = :status WHERE w.id = :id")
    int updateStatusById(@Param("id") UUID id, @Param("status") WaveStatus status);

    @Modifying
    @Query(value = "DELETE FROM wave_vehicles", nativeQuery = true)
    int clearSelectedVehicles();

    @Modifying
    @Query(value = """
            DELETE FROM wave_vehicles wv
            USING vehicles v
            WHERE wv.vehicle_id = v.id
              AND v.layout_id = :layoutId
            """, nativeQuery = true)
    int clearSelectedVehiclesByLayoutId(@Param("layoutId") UUID layoutId);
}

package com.hmd.warehouseserver.vehicle.repository;

import com.hmd.warehouseserver.vehicle.entity.Job;
import com.hmd.warehouseserver.vehicle.entity.JobStatus;
import com.hmd.warehouseserver.vehicle.entity.Vehicle;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface JobRepository extends JpaRepository<Job, UUID> {

    @Modifying
    @Query("UPDATE Job j SET j.isActive = false")
    int deactivateAll();

    @Modifying
    @Query("UPDATE Job j SET j.isActive = false WHERE j.wave.id = :waveId")
    int deactivateByWaveId(@Param("waveId") UUID waveId);

    Optional<Job> findByVehicleAndIsActiveTrue(Vehicle vehicle);

    @Query("""
            SELECT j FROM Job j
            WHERE j.vehicle.layout.id = :layoutId
              AND j.vehicle.code = :code
              AND j.isActive = true
              AND j.status = :status
            """)
    Optional<Job> findActiveByVehicleLayoutAndCodeAndStatus(
            @Param("layoutId") UUID layoutId,
            @Param("code") String code,
            @Param("status") JobStatus status);

    @Query("SELECT j FROM Job j WHERE j.vehicle.code = :code AND j.isActive = true")
    Optional<Job> findActiveByVehicleCode(@Param("code") String code);

    @Query("SELECT j FROM Job j WHERE j.vehicle.id IN :vehicleIds AND j.status = :status AND j.isActive = true")
    List<Job> findByVehicleIdInAndStatusAndIsActiveTrue(@Param("vehicleIds") List<UUID> vehicleIds, @Param("status") JobStatus status);

    @Query("SELECT j FROM Job j WHERE j.wave.id = :waveId AND j.isActive = true")
    List<Job> findActiveByWaveId(@Param("waveId") UUID waveId);

    @Query("SELECT j FROM Job j WHERE j.wave.id = :waveId")
    List<Job> findByWaveId(@Param("waveId") UUID waveId);

    @Modifying
    @Query(value = """
            DELETE FROM jobs j
            USING vehicles v
            WHERE j.vehicle_id = v.id
              AND v.layout_id = :layoutId
            """, nativeQuery = true)
    int deleteByVehicleLayoutId(@Param("layoutId") UUID layoutId);
}

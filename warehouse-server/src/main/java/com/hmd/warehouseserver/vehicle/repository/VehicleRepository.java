package com.hmd.warehouseserver.vehicle.repository;

import com.hmd.warehouseserver.vehicle.entity.Vehicle;
import com.hmd.warehouseserver.vehicle.entity.VehicleStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.List;
import java.util.UUID;

public interface VehicleRepository extends JpaRepository<Vehicle, UUID> {

    Optional<Vehicle> findByLayoutIdAndCode(UUID layoutId, String code);

    List<Vehicle> findByStatusOrderByCodeAsc(VehicleStatus status);

    List<Vehicle> findByLayoutIdOrderByCodeAsc(UUID layoutId);

    List<Vehicle> findByLayoutIdAndStatusOrderByCodeAsc(UUID layoutId, VehicleStatus status);

    @Modifying
    @Query("UPDATE Vehicle v SET v.status = :status WHERE v.status = :fromStatus")
    int updateStatusWhere(@Param("fromStatus") VehicleStatus fromStatus, @Param("status") VehicleStatus status);

    @Modifying
    @Query("UPDATE Vehicle v SET v.status = :status WHERE v.id = :id")
    int updateStatusById(@Param("id") UUID id, @Param("status") VehicleStatus status);
}

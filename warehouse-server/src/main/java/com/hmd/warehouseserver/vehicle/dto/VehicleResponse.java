package com.hmd.warehouseserver.vehicle.dto;

import com.hmd.warehouseserver.vehicle.entity.VehicleStatus;
import com.hmd.warehouseserver.warehouse.entity.XyCoordinate;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class VehicleResponse {
    private UUID id;
    private String code;
    private UUID layoutId;
    private VehicleStatus status;
    private XyCoordinate startPos;
    private Double maxSpeedCellsPerSec;
    private JobResponse job;
    private Instant createdAt;
    private Instant updatedAt;
}

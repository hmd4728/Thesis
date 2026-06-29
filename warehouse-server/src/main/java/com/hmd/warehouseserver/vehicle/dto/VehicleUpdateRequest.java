package com.hmd.warehouseserver.vehicle.dto;

import com.hmd.warehouseserver.vehicle.entity.VehicleStatus;
import com.hmd.warehouseserver.warehouse.entity.XyCoordinate;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class VehicleUpdateRequest {

    private String code;

    private XyCoordinate startPos;

    private VehicleStatus status;
}

package com.hmd.warehouseserver.vehicle.dto;

import com.hmd.warehouseserver.warehouse.entity.XyCoordinate;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class VehicleDto {

    @NotBlank
    private String code;

    /** Optional; if null, server assigns position from layout depot grid (upload-vehicles). */
    private XyCoordinate startPos;
}

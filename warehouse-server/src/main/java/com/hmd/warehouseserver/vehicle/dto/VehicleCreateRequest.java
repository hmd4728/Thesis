package com.hmd.warehouseserver.vehicle.dto;

import com.hmd.warehouseserver.warehouse.entity.XyCoordinate;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class VehicleCreateRequest {

    @NotBlank
    private String code;

    @NotNull
    private XyCoordinate startPos;

    @NotNull
    private UUID layoutId;
}

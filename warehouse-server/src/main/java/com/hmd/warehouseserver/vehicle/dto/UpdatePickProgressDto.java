package com.hmd.warehouseserver.vehicle.dto;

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
public class UpdatePickProgressDto {

    @NotBlank
    private String vehicleCode;

    @NotNull
    private UUID layoutId;

    @NotBlank
    private String cartonId;
}

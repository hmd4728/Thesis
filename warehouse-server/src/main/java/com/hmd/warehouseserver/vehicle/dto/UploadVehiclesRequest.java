package com.hmd.warehouseserver.vehicle.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class UploadVehiclesRequest {

    @NotEmpty
    @Valid
    private List<VehicleDto> vehicles;
}

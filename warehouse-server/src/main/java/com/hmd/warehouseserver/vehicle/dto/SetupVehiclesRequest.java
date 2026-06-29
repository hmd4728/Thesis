package com.hmd.warehouseserver.vehicle.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.UUID;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SetupVehiclesRequest {

    @NotEmpty
    private List<String> codes;

    @NotNull
    private UUID layoutId;
}

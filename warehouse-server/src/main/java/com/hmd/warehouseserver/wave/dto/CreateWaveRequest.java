package com.hmd.warehouseserver.wave.dto;

import jakarta.validation.constraints.NotEmpty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.UUID;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreateWaveRequest {

    @NotEmpty
    private List<UUID> orderIds;

    private List<UUID> vehicleIds;
}

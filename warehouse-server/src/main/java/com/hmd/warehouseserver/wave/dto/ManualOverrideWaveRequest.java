package com.hmd.warehouseserver.wave.dto;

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
public class ManualOverrideWaveRequest {

    private List<UUID> orderIds;
    private List<UUID> vehicleIds;
}

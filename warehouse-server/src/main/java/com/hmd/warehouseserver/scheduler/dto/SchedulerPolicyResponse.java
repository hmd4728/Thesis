package com.hmd.warehouseserver.scheduler.dto;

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
public class SchedulerPolicyResponse {

    private UUID id;
    private boolean enabled;
    private int maxOrdersPerWave;
    private int maxVehiclesPerWave;
    private boolean autoPreview;
    private Instant createdAt;
    private Instant updatedAt;
}

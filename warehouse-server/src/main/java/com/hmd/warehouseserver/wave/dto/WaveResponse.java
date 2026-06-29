package com.hmd.warehouseserver.wave.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class WaveResponse {

    private UUID id;
    private String code;
    private String status;
    private String source;
    private int numberOfOrders;
    private List<UUID> selectedVehicleIds;
    private List<String> selectedVehicleCodes;
    private UUID layoutId;
    private double estimatedPickingTime;
    private double avgOrderCompletionTime;
    private double estimatedVehiclesStoppingTime;
    private Instant createdAt;
    private Instant updatedAt;
    private String createdBy;
    private String updatedBy;
}

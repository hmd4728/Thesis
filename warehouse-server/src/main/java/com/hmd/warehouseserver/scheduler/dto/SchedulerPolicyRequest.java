package com.hmd.warehouseserver.scheduler.dto;

import jakarta.validation.constraints.Min;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SchedulerPolicyRequest {

    private Boolean enabled;

    @Min(1)
    private Integer maxOrdersPerWave;

    @Min(1)
    private Integer maxVehiclesPerWave;

    private Boolean autoPreview;
}

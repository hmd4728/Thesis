package com.hmd.warehouseserver.scheduler.dto;

import com.hmd.warehouseserver.wave.dto.WaveResponse;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SchedulerRunResponse {

    private boolean scheduled;
    private String message;
    private WaveResponse wave;
}

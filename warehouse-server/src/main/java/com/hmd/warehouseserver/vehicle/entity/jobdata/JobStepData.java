package com.hmd.warehouseserver.vehicle.entity.jobdata;

import com.hmd.warehouseserver.vehicle.entity.Action;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class JobStepData {
    private JobCoordinate2D coordinate;
    private Action action;
    private JobCoordinate2D pickPos;
}

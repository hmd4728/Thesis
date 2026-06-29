package com.hmd.warehouseserver.vehicle.entity.jobdata;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class JobConflictData {
    private JobCoordinate2D coordinate;
    private String resolution;
    private int t;
    private String conflictType;
    private String vehicleCode;
}

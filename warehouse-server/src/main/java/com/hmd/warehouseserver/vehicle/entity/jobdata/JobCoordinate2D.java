package com.hmd.warehouseserver.vehicle.entity.jobdata;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class JobCoordinate2D {
    private int x;
    private int y;
}

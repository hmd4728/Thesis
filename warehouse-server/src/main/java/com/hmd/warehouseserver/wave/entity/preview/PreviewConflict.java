package com.hmd.warehouseserver.wave.entity.preview;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PreviewConflict {
    private PreviewCoordinate2D coordinate;
    private String resolution;
    private int t;
    private String conflictType;
    private String vehicleCode;
}

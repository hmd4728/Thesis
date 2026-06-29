package com.hmd.warehouseserver.wave.entity.preview;

import com.hmd.warehouseserver.vehicle.entity.Action;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PreviewStep {
    private PreviewCoordinate2D coordinate;
    private Action action;
    private PreviewCoordinate2D pickPos;
}

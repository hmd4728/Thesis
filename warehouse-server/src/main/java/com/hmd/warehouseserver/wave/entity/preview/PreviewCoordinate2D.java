package com.hmd.warehouseserver.wave.entity.preview;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PreviewCoordinate2D {
    private int x;
    private int y;
}

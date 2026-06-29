package com.hmd.warehouseserver.wave.entity.preview;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PreviewCarton {
    private String id;
    private int shelfOrder;
    private PreviewCoordinate3D coordinate;
}

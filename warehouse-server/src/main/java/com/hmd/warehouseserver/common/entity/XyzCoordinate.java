package com.hmd.warehouseserver.common.entity;

import jakarta.persistence.Embeddable;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Embeddable
@Data
@NoArgsConstructor
@AllArgsConstructor
public class XyzCoordinate {
    private int x;
    private int y;
    private int z;
}

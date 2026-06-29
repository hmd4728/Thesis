package com.hmd.warehouseserver.algorithm.model;

public record Constraint(
        String vehicleCode,
        int t,
        int x,
        int y,
        boolean edge,
        Integer fromX,
        Integer fromY,
        Integer toX,
        Integer toY
) {
}

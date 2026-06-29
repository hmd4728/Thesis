package com.hmd.warehouseserver.algorithm.model;

public record Conflict(
        String vehicleA,
        String vehicleB,
        int x,
        int y,
        int t,
        boolean edge
) {
}

package com.hmd.warehouseserver.algorithm.model;

import com.hmd.warehouseserver.vehicle.entity.Action;

public record Step(
        int x,
        int y,
        int t,
        Action action,
        Pos pickPos
) {
    public Pos position() {
        return new Pos(x, y);
    }
}

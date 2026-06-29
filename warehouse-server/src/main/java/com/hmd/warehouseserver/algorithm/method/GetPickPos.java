package com.hmd.warehouseserver.algorithm.method;

import com.hmd.warehouseserver.algorithm.model.AlgoCarton;
import com.hmd.warehouseserver.algorithm.model.Pos;

public final class GetPickPos {

    private GetPickPos() {
    }

    public static Pos fromCarton(AlgoCarton carton) {
        if (carton.shelfOrder() % 2 == 1) {
            return new Pos(carton.x() - 1, carton.y());
        }
        return new Pos(carton.x() + 1, carton.y());
    }
}

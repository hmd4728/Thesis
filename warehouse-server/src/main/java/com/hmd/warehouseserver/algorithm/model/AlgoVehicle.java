package com.hmd.warehouseserver.algorithm.model;

import java.util.List;

public record AlgoVehicle(
        String code,
        Pos start,
        Pos drop,
        AlgoJob job,
        List<Step> path,
        List<List<Conflict>> conflicts
) {
}

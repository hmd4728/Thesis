package com.hmd.warehouseserver.algorithm.model;

public record AlgoCarton(
        String id,
        int shelfOrder,
        int x,
        int y,
        int z
) {
    public Pos coordinate2d() {
        return new Pos(x, y);
    }
}

package com.hmd.warehouseserver.algorithm.method;

public enum CellType {
    SHELF("6"),
    DROP_ZONE("y"),
    DEPOT("x"),
    AISLE("."),
    UNKNOWN("");

    private final String code;

    CellType(String code) {
        this.code = code;
    }

    public String code() {
        return code;
    }

    public boolean isBlocked() {
        return this == SHELF || this == DROP_ZONE;
    }

    public static CellType fromCode(String code) {
        for (CellType ct : values()) {
            if (ct.code.equals(code)) return ct;
        }
        return UNKNOWN;
    }
}

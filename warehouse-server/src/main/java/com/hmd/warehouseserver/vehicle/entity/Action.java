package com.hmd.warehouseserver.vehicle.entity;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

public enum Action {
    MOVE("move"),
    PICK("pick"),
    STOP("stop"),
    DROP("drop");

    private final String value;

    Action(String value) {
        this.value = value;
    }

    @JsonValue
    public String getValue() {
        return value;
    }

    @JsonCreator
    public static Action fromValue(String v) {
        if (v == null) {
            return null;
        }
        for (Action a : values()) {
            if (a.value.equalsIgnoreCase(v)) {
                return a;
            }
        }
        throw new IllegalArgumentException("Unknown action: " + v);
    }
}

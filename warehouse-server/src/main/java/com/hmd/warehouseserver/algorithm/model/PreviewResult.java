package com.hmd.warehouseserver.algorithm.model;

import java.util.List;

public record PreviewResult(
        NoConflictResult noConflictResult,
        AlgoRunResult cbsResult,
        AlgoRunResult cooperativeAStarResult,
        AlgoRunResult eecbsResult
) {
    public record NoConflictResult(
            AlgoMetrics metrics,
            List<ConflictPoint> conflictsToResolve,
            List<AlgoVehicle> vehicles
    ) {
    }

    public record AlgoRunResult(
            AlgoMetrics metrics,
            List<AlgoVehicle> vehicles
    ) {
    }

    public record ConflictPoint(
            List<String> codes,
            int t,
            int x,
            int y
    ) {
    }
}

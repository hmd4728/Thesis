package com.hmd.warehouseserver.algorithm.model;

import com.hmd.warehouseserver.vehicle.entity.Action;

import java.util.List;

public record AlgoMetrics(
        double estimatedPickingTime,
        double estimatedVehiclesStoppingTime,
        int idleSteps,
        double totalPathLength,
        double averagePathLength,
        int conflictsResolved,
        int totalConstraintsAdded
) {
    public static final AlgoMetrics EMPTY = new AlgoMetrics(0, 0, 0, 0, 0, 0, 0);

    public static AlgoMetrics fromPaths(
            List<AlgoVehicle> vehicles,
            double vehicleCellMovingTime,
            int conflictsResolved,
            int totalConstraintsAdded
    ) {
        int estimatedPickingTime = 0;
        int totalPathLength = 0;
        int idleSteps = 0;
        int activeVehicles = 0;

        for (AlgoVehicle vehicle : vehicles) {
            if (vehicle.path() == null || vehicle.path().isEmpty()) continue;
            activeVehicles++;
            estimatedPickingTime = Math.max(estimatedPickingTime, vehicle.path().size());

            int moveCount = 0, stopCount = 0;
            for (Step step : vehicle.path()) {
                if (step.action() == Action.MOVE) moveCount++;
                else if (step.action() == Action.STOP) stopCount++;
            }
            totalPathLength += moveCount;
            idleSteps += stopCount;
        }

        double averagePathLength = activeVehicles == 0 ? 0 : (double) totalPathLength / activeVehicles;
        double estimatedVehiclesStoppingTime = idleSteps * Math.max(vehicleCellMovingTime, 0);

        return new AlgoMetrics(
                estimatedPickingTime,
                estimatedVehiclesStoppingTime,
                idleSteps,
                totalPathLength,
                averagePathLength,
                conflictsResolved,
                totalConstraintsAdded
        );
    }
}

package com.hmd.warehouseserver.algorithm.method;

import com.hmd.warehouseserver.algorithm.model.AlgoCarton;
import com.hmd.warehouseserver.algorithm.model.AlgoJob;
import com.hmd.warehouseserver.algorithm.model.AlgoMetrics;
import com.hmd.warehouseserver.algorithm.model.AlgoVehicle;
import com.hmd.warehouseserver.algorithm.model.PreviewResult;
import com.hmd.warehouseserver.algorithm.model.Step;
import com.hmd.warehouseserver.algorithm.model.Pos;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class GeneratePreview {

    private GeneratePreview() {
    }

    public static PreviewResult run(
            List<AlgoCarton> cartons,
            List<AlgoVehicle> vehicles,
            Pos dropPos,
            List<List<String>> grid,
            double vehicleCellMovingTime
    ) {
        return run(cartons, vehicles, dropPos, grid, vehicleCellMovingTime, true);
    }

    /**
     * @param useLkh3 true → LKH-3 joint assignment+sequencing;
     *                false → baseline KMeans + Nn2Opt
     */
    public static PreviewResult run(
            List<AlgoCarton> cartons,
            List<AlgoVehicle> vehicles,
            Pos dropPos,
            List<List<String>> grid,
            double vehicleCellMovingTime,
            boolean useLkh3
    ) {
        // Phase 1+2: assignment + sequencing
        List<AlgoJob> optimizedJobs;
        if (useLkh3) {
            optimizedJobs = Lkh3Solver.solve(
                    cartons,
                    vehicles.stream().map(AlgoVehicle::start).toList(),
                    vehicles.stream().map(AlgoVehicle::drop).toList(),
                    grid);
        } else {
            List<AlgoJob> clustered = KMeans.cluster(cartons, vehicles.size());
            optimizedJobs = new ArrayList<>();
            for (int i = 0; i < vehicles.size(); i++) {
                AlgoJob job = i < clustered.size() ? clustered.get(i) : new AlgoJob(List.of());
                optimizedJobs.add(Nn2Opt.optimizeJob(job, vehicles.get(i).start(), vehicles.get(i).drop()));
            }
        }

        List<AlgoVehicle> withJobs = new ArrayList<>();
        for (int i = 0; i < vehicles.size(); i++) {
            AlgoVehicle base = vehicles.get(i);
            withJobs.add(new AlgoVehicle(
                    base.code(), base.start(), base.drop(),
                    optimizedJobs.get(i), List.of(), List.of()));
        }

        // Phase 3: run all MAPF planners, collect results
        List<MapfPlanner> planners = MapfPlanners.all();
        List<PreviewResult.AlgoRunResult> algoResults = new ArrayList<>();

        // First planner (nc) also provides conflict baseline
        PreviewResult.AlgoRunResult ncResult = null;
        List<AlgoVehicle> ncVehicles = null;

        for (MapfPlanner planner : planners) {
            PreviewResult.AlgoRunResult result = runSafe(planner, grid, withJobs, vehicleCellMovingTime);
            algoResults.add(result);
            if ("nc".equals(planner.algoKey())) {
                ncResult = result;
                ncVehicles = result.vehicles();
            }
        }

        // Fallback if nc planner failed
        if (ncResult == null || ncVehicles == null) {
            ncVehicles = List.of();
            ncResult = new PreviewResult.AlgoRunResult(AlgoMetrics.EMPTY, List.of());
        }

        List<PreviewResult.ConflictPoint> conflictsToResolve = detectConflictsFromPaths(ncVehicles);

        // Build result: nc gets special treatment (NoConflictResult), rest are AlgoRunResults
        PreviewResult.AlgoRunResult cbsResult = findByKey(algoResults, planners, "cbs");
        PreviewResult.AlgoRunResult caResult = findByKey(algoResults, planners, "ca");
        PreviewResult.AlgoRunResult eecbsResult = findByKey(algoResults, planners, "eecbs");

        return new PreviewResult(
                new PreviewResult.NoConflictResult(ncResult.metrics(), conflictsToResolve, ncVehicles),
                cbsResult,
                caResult,
                eecbsResult
        );
    }

    static PreviewResult.AlgoRunResult runSafe(
            MapfPlanner planner,
            List<List<String>> grid,
            List<AlgoVehicle> vehicles,
            double vehicleCellMovingTime
    ) {
        try {
            MapfPlanner.Result r = planner.solve(grid, vehicles);
            AlgoMetrics metrics = AlgoMetrics.fromPaths(
                    r.vehicles(), vehicleCellMovingTime,
                    r.conflictsResolved(), r.totalConstraintsAdded());
            return new PreviewResult.AlgoRunResult(metrics, r.vehicles());
        } catch (Exception e) {
            return new PreviewResult.AlgoRunResult(AlgoMetrics.EMPTY, List.of());
        }
    }

    private static PreviewResult.AlgoRunResult findByKey(
            List<PreviewResult.AlgoRunResult> results,
            List<MapfPlanner> planners,
            String key
    ) {
        for (int i = 0; i < planners.size(); i++) {
            if (key.equals(planners.get(i).algoKey())) {
                return results.get(i);
            }
        }
        return new PreviewResult.AlgoRunResult(AlgoMetrics.EMPTY, List.of());
    }

    private static List<PreviewResult.ConflictPoint> detectConflictsFromPaths(List<AlgoVehicle> vehicles) {
        Map<String, List<String>> occupancy = new HashMap<>();
        for (AlgoVehicle vehicle : vehicles) {
            if (vehicle.path() == null) continue;
            for (Step step : vehicle.path()) {
                String key = step.x() + "," + step.y() + "," + step.t();
                occupancy.computeIfAbsent(key, ignore -> new ArrayList<>()).add(vehicle.code());
            }
        }

        List<PreviewResult.ConflictPoint> conflicts = new ArrayList<>();
        for (Map.Entry<String, List<String>> entry : occupancy.entrySet()) {
            if (entry.getValue().size() <= 1) continue;
            String[] parts = entry.getKey().split(",");
            conflicts.add(new PreviewResult.ConflictPoint(
                    entry.getValue(),
                    Integer.parseInt(parts[2]),
                    Integer.parseInt(parts[0]),
                    Integer.parseInt(parts[1])
            ));
        }

        conflicts.sort(Comparator.comparingInt(PreviewResult.ConflictPoint::t));
        return conflicts;
    }
}

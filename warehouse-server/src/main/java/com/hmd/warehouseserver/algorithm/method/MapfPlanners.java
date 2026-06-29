package com.hmd.warehouseserver.algorithm.method;

import java.util.List;

/**
 * Registry of all available MAPF planners.
 * Adding a new algorithm = add one entry here.
 */
public final class MapfPlanners {

    private MapfPlanners() {
    }

    public static List<MapfPlanner> all() {
        return List.of(
                noConflict(),
                cbs(),
                cooperativeAStar(),
                eecbs()
        );
    }

    public static MapfPlanner noConflict() {
        return new MapfPlanner() {
            @Override public String algoKey() { return "nc"; }
            @Override public Result solve(List<List<String>> grid, List<com.hmd.warehouseserver.algorithm.model.AlgoVehicle> vehicles) {
                var v = NoConflictAStar.run(grid, vehicles);
                return new Result(v, 0, 0);
            }
        };
    }

    public static MapfPlanner cbs() {
        return new MapfPlanner() {
            @Override public String algoKey() { return "cbs"; }
            @Override public Result solve(List<List<String>> grid, List<com.hmd.warehouseserver.algorithm.model.AlgoVehicle> vehicles) {
                var r = Cbs.run(grid, vehicles);
                return new Result(r.vehicles(), r.conflictsResolved(), r.totalConstraintsAdded());
            }
        };
    }

    public static MapfPlanner cooperativeAStar() {
        return new MapfPlanner() {
            @Override public String algoKey() { return "ca"; }
            @Override public Result solve(List<List<String>> grid, List<com.hmd.warehouseserver.algorithm.model.AlgoVehicle> vehicles) {
                var v = CooperativeAStar.run(grid, vehicles);
                return new Result(v, 0, 0);
            }
        };
    }

    public static MapfPlanner eecbs() {
        return new MapfPlanner() {
            @Override public String algoKey() { return "eecbs"; }
            @Override public Result solve(List<List<String>> grid, List<com.hmd.warehouseserver.algorithm.model.AlgoVehicle> vehicles) {
                var r = Eecbs.run(grid, vehicles);
                return new Result(r.vehicles(), r.conflictsResolved(), r.totalConstraintsAdded());
            }
        };
    }
}

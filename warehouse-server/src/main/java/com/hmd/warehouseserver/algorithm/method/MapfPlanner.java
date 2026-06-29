package com.hmd.warehouseserver.algorithm.method;

import com.hmd.warehouseserver.algorithm.model.AlgoVehicle;

import java.util.List;

/**
 * Common interface for MAPF (Multi-Agent Path Finding) solvers.
 * Each implementation provides an algorithm key for identification
 * and a solve method that computes collision-free paths.
 */
public interface MapfPlanner {

    String algoKey();

    Result solve(List<List<String>> grid, List<AlgoVehicle> vehicles);

    record Result(List<AlgoVehicle> vehicles, int conflictsResolved, int totalConstraintsAdded) {}
}

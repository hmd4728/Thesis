package com.hmd.warehouseserver.algorithm.method;

import com.hmd.warehouseserver.algorithm.model.AlgoCarton;
import com.hmd.warehouseserver.algorithm.model.AlgoVehicle;
import com.hmd.warehouseserver.algorithm.model.Conflict;
import com.hmd.warehouseserver.algorithm.model.Constraint;
import com.hmd.warehouseserver.algorithm.model.Pos;
import com.hmd.warehouseserver.algorithm.model.Step;
import com.hmd.warehouseserver.vehicle.entity.Action;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Shared utility methods for MAPF algorithms (CBS, EECBS, CA*, NoConflictAStar).
 * Eliminates code duplication across algorithm implementations.
 */
public final class MapfUtils {

    private MapfUtils() {
    }


    /**
     * Finds the first vertex or edge (swap) conflict among the given paths.
     * Returns {@code null} if the paths are conflict-free.
     */
    public static Conflict detectConflict(Map<String, List<Step>> paths) {
        int maxT = maxTimestep(paths);

        // Vertex conflicts
        for (int t = 0; t <= maxT; t++) {
            Map<String, String> occupancy = new HashMap<>();
            for (var entry : paths.entrySet()) {
                Step step = stepAtTime(entry.getValue(), t);
                String key = step.x() + "," + step.y();
                if (occupancy.containsKey(key)) {
                    return new Conflict(occupancy.get(key), entry.getKey(), step.x(), step.y(), t, false);
                }
                occupancy.put(key, entry.getKey());
            }
        }

        // Edge (swap) conflicts
        for (int t = 1; t <= maxT; t++) {
            List<String> agents = new ArrayList<>(paths.keySet());
            for (int i = 0; i < agents.size(); i++) {
                for (int j = i + 1; j < agents.size(); j++) {
                    String a = agents.get(i), b = agents.get(j);
                    Step aPrev = stepAtTime(paths.get(a), t - 1);
                    Step aCurr = stepAtTime(paths.get(a), t);
                    Step bPrev = stepAtTime(paths.get(b), t - 1);
                    Step bCurr = stepAtTime(paths.get(b), t);
                    if (aPrev.x() == bCurr.x() && aPrev.y() == bCurr.y()
                            && bPrev.x() == aCurr.x() && bPrev.y() == aCurr.y()) {
                        return new Conflict(a, b, aCurr.x(), aCurr.y(), t, true);
                    }
                }
            }
        }
        return null;
    }

    /**
     * Counts all pairwise conflicts (vertex + edge) across all agents.
     * Uses proper C(N,2) counting for N agents at the same cell.
     */
    public static int countPairwiseConflicts(Map<String, List<Step>> paths) {
        int maxT = maxTimestep(paths);
        List<String> agents = new ArrayList<>(paths.keySet());
        int count = 0;

        // Vertex conflicts — pairwise
        for (int t = 0; t <= maxT; t++) {
            for (int i = 0; i < agents.size(); i++) {
                Step si = stepAtTime(paths.get(agents.get(i)), t);
                for (int j = i + 1; j < agents.size(); j++) {
                    Step sj = stepAtTime(paths.get(agents.get(j)), t);
                    if (si.x() == sj.x() && si.y() == sj.y()) {
                        count++;
                    }
                }
            }
        }

        // Edge (swap) conflicts — pairwise
        for (int t = 1; t <= maxT; t++) {
            for (int i = 0; i < agents.size(); i++) {
                for (int j = i + 1; j < agents.size(); j++) {
                    Step aPrev = stepAtTime(paths.get(agents.get(i)), t - 1);
                    Step aCurr = stepAtTime(paths.get(agents.get(i)), t);
                    Step bPrev = stepAtTime(paths.get(agents.get(j)), t - 1);
                    Step bCurr = stepAtTime(paths.get(agents.get(j)), t);
                    if (aPrev.x() == bCurr.x() && aPrev.y() == bCurr.y()
                            && bPrev.x() == aCurr.x() && bPrev.y() == aCurr.y()) {
                        count++;
                    }
                }
            }
        }
        return count;
    }

    /**
     * Checks whether a specific pair of paths has at least one conflict.
     */
    public static boolean hasPairwiseConflict(List<Step> pathA, List<Step> pathB) {
        int maxT = Math.max(
                pathA.isEmpty() ? 0 : pathA.get(pathA.size() - 1).t(),
                pathB.isEmpty() ? 0 : pathB.get(pathB.size() - 1).t());

        for (int t = 0; t <= maxT; t++) {
            Step sa = stepAtTime(pathA, t);
            Step sb = stepAtTime(pathB, t);
            if (sa.x() == sb.x() && sa.y() == sb.y()) return true;
        }
        for (int t = 1; t <= maxT; t++) {
            Step aPrev = stepAtTime(pathA, t - 1), aCurr = stepAtTime(pathA, t);
            Step bPrev = stepAtTime(pathB, t - 1), bCurr = stepAtTime(pathB, t);
            if (aPrev.x() == bCurr.x() && aPrev.y() == bCurr.y()
                    && bPrev.x() == aCurr.x() && bPrev.y() == aCurr.y()) {
                return true;
            }
        }
        return false;
    }


    public static Constraint createConstraint(
            Conflict conflict, String agent, Map<String, List<Step>> paths
    ) {
        if (!conflict.edge()) {
            return new Constraint(agent, conflict.t(), conflict.x(), conflict.y(),
                    false, null, null, null, null);
        }
        List<Step> agentPath = paths.get(agent);
        Step prev = stepAtTime(agentPath, Math.max(conflict.t() - 1, 0));
        Step curr = stepAtTime(agentPath, conflict.t());
        return new Constraint(agent, conflict.t(), curr.x(), curr.y(),
                true, prev.x(), prev.y(), curr.x(), curr.y());
    }

    public static boolean isConstrained(
            String vehicleCode, List<Constraint> constraints,
            int fromX, int fromY, int toX, int toY, int t
    ) {
        for (Constraint c : constraints) {
            if (!vehicleCode.equals(c.vehicleCode()) || c.t() != t) continue;
            if (!c.edge() && c.x() == toX && c.y() == toY) return true;
            if (c.edge()
                    && Objects.equals(c.fromX(), fromX)
                    && Objects.equals(c.fromY(), fromY)
                    && Objects.equals(c.toX(), toX)
                    && Objects.equals(c.toY(), toY)) {
                return true;
            }
        }
        return false;
    }


    public static Step stepAtTime(List<Step> path, int t) {
        if (path == null || path.isEmpty()) {
            return new Step(0, 0, t, Action.STOP, null);
        }
        for (Step step : path) {
            if (step.t() == t) return step;
        }
        return path.get(path.size() - 1);
    }

    public static boolean isBlocked(List<List<String>> grid, int x, int y) {
        if (y < 0 || x < 0 || y >= grid.size() || x >= grid.get(0).size()) return true;
        return CellType.fromCode(grid.get(y).get(x)).isBlocked();
    }

    public static int manhattan(Pos a, Pos b) {
        return Math.abs(a.x() - b.x()) + Math.abs(a.y() - b.y());
    }


    /**
     * Packs (x, y, t) into a long. Supports x,y up to 65535, t up to ~4 billion.
     */
    public static long packXYT(int x, int y, int t) {
        return ((long) (x & 0xFFFF) << 48) | ((long) (y & 0xFFFF) << 32) | (t & 0xFFFFFFFFL);
    }

    /**
     * Packs a directed edge (x1,y1)→(x2,y2) at time t. Coords up to 1023, t up to ~16M.
     */
    public static long packEdge(int x1, int y1, int x2, int y2, int t) {
        return ((long) (x1 & 0x3FF) << 54) | ((long) (y1 & 0x3FF) << 44)
                | ((long) (x2 & 0x3FF) << 34) | ((long) (y2 & 0x3FF) << 24)
                | (t & 0xFFFFFFL);
    }


    private static int maxTimestep(Map<String, List<Step>> paths) {
        return paths.values().stream()
                .map(p -> p.isEmpty() ? 0 : p.get(p.size() - 1).t())
                .max(Integer::compareTo)
                .orElse(0);
    }


    @FunctionalInterface
    public interface SegmentSolver {
        SegmentResult plan(Pos start, Pos goal, int startTime);
    }

    public record SegmentResult(List<Step> path, int fMin) {}

    public record RouteResult(List<Step> route, int fMin) {}

    /**
     * Builds a full pick→drop→return route for a single vehicle.
     * The low-level path search is delegated to {@code solver}, so this
     * method works with both constrained A* (CBS) and focal A* (EECBS).
     */
    public static RouteResult buildVehicleRoute(AlgoVehicle vehicle, SegmentSolver solver) {
        List<Step> route = new ArrayList<>();
        Pos current = vehicle.start();
        int t = 0;
        int totalFMin = 0;

        for (AlgoCarton carton : vehicle.job().cartons()) {
            Pos pickPos = GetPickPos.fromCarton(carton);

            // Segment: current → pick position
            SegmentResult toPick = solver.plan(current, pickPos, t);
            if (toPick.path == null) return null;
            route.addAll(toPick.path);
            totalFMin += toPick.fMin;
            t = route.isEmpty() ? t : route.get(route.size() - 1).t();
            current = pickPos;

            // PICK action (fixed 1 timestep)
            route.add(new Step(current.x(), current.y(), ++t, Action.PICK, new Pos(carton.x(), carton.y())));
            totalFMin++;

            // Segment: pick position → drop zone
            SegmentResult toDrop = solver.plan(current, vehicle.drop(), t);
            if (toDrop.path == null) return null;
            route.addAll(toDrop.path);
            totalFMin += toDrop.fMin;
            t = route.get(route.size() - 1).t();
            current = vehicle.drop();

            // DROP action (fixed 1 timestep)
            route.add(new Step(current.x(), current.y(), ++t, Action.DROP, null));
            totalFMin++;
        }

        // Segment: drop zone → start (return home)
        SegmentResult back = solver.plan(current, vehicle.start(), t);
        if (back.path == null) return null;
        route.addAll(back.path);
        totalFMin += back.fMin;

        return new RouteResult(route, totalFMin);
    }
}

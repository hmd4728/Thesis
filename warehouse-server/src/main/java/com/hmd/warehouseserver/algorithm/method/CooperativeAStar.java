package com.hmd.warehouseserver.algorithm.method;

import com.hmd.warehouseserver.algorithm.model.AlgoCarton;
import com.hmd.warehouseserver.algorithm.model.AlgoVehicle;
import com.hmd.warehouseserver.algorithm.model.Pos;
import com.hmd.warehouseserver.algorithm.model.Step;
import com.hmd.warehouseserver.vehicle.entity.Action;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.PriorityQueue;
import java.util.Set;

/**
 * Cooperative A* (CA*) — sequential MAPF with a shared reservation table.
 * Each vehicle plans in priority order; later vehicles avoid cells and edges
 * already claimed by earlier vehicles.
 */
public final class CooperativeAStar {

    private static final int[][] DIRS = {
            {0, 1}, {1, 0}, {0, -1}, {-1, 0}, {0, 0} // 4 moves + wait
    };

    private static final int MAX_TIME_HORIZON = 2000;

    private CooperativeAStar() {
    }

    public static List<AlgoVehicle> run(List<List<String>> grid, List<AlgoVehicle> vehicles) {
        Set<Long> vertexReservations = new HashSet<>();
        Set<Long> edgeReservations = new HashSet<>();
        List<AlgoVehicle> planned = new ArrayList<>();

        for (AlgoVehicle vehicle : vehicles) {
            List<Step> path = planVehicle(grid, vehicle, vertexReservations, edgeReservations);
            registerReservations(path, vertexReservations, edgeReservations);
            planned.add(new AlgoVehicle(
                    vehicle.code(),
                    vehicle.start(),
                    vehicle.drop(),
                    vehicle.job(),
                    path,
                    List.of()
            ));
        }
        return planned;
    }

    private static List<Step> planVehicle(
            List<List<String>> grid,
            AlgoVehicle vehicle,
            Set<Long> vertexRes,
            Set<Long> edgeRes
    ) {
        List<Step> fullPath = new ArrayList<>();
        Pos current = vehicle.start();
        int t = 0;

        for (AlgoCarton carton : vehicle.job().cartons()) {
            Pos pickPos = GetPickPos.fromCarton(carton);

            List<Step> toPick = aStarReserved(grid, current, pickPos, t, vertexRes, edgeRes);
            if (toPick == null) {
                throw new IllegalStateException(
                        "CA*: no path to carton for vehicle " + vehicle.code());
            }
            fullPath.addAll(toPick);
            t = fullPath.isEmpty() ? t : fullPath.getLast().t();
            current = pickPos;

            fullPath.add(new Step(current.x(), current.y(), ++t, Action.PICK,
                    new Pos(carton.x(), carton.y())));

            List<Step> toDrop = aStarReserved(grid, current, vehicle.drop(), t, vertexRes, edgeRes);
            if (toDrop == null) {
                throw new IllegalStateException(
                        "CA*: no path to drop for vehicle " + vehicle.code());
            }
            fullPath.addAll(toDrop);
            t = fullPath.getLast().t();
            current = vehicle.drop();
            fullPath.add(new Step(current.x(), current.y(), ++t, Action.DROP, null));
        }

        List<Step> back = aStarReserved(grid, current, vehicle.start(), t, vertexRes, edgeRes);
        if (back == null) {
            throw new IllegalStateException(
                    "CA*: no return path for vehicle " + vehicle.code());
        }
        fullPath.addAll(back);

        return fullPath;
    }

    private static List<Step> aStarReserved(
            List<List<String>> grid,
            Pos start,
            Pos goal,
            int startTime,
            Set<Long> vertexRes,
            Set<Long> edgeRes
    ) {
        PriorityQueue<Node> open = new PriorityQueue<>(Comparator.comparingInt(n -> n.f));
        Set<Long> closed = new HashSet<>();
        open.add(new Node(start.x(), start.y(), startTime, 0, MapfUtils.manhattan(start, goal), null));

        while (!open.isEmpty()) {
            Node cur = open.poll();
            long closedKey = MapfUtils.packXYT(cur.x, cur.y, cur.t);
            if (!closed.add(closedKey)) {
                continue;
            }
            if (cur.x == goal.x() && cur.y == goal.y()) {
                return reconstructPath(cur, startTime);
            }
            if (cur.t - startTime > MAX_TIME_HORIZON) {
                return null;
            }

            for (int[] dir : DIRS) {
                int nx = cur.x + dir[0];
                int ny = cur.y + dir[1];
                int nt = cur.t + 1;

                if (dir[0] == 0 && dir[1] == 0) {
                    // wait action — same cell, only check vertex reservation
                    if (vertexRes.contains(MapfUtils.packXYT(nx, ny, nt))) {
                        continue;
                    }
                } else {
                    if (MapfUtils.isBlocked(grid, nx, ny)) {
                        continue;
                    }
                    if (vertexRes.contains(MapfUtils.packXYT(nx, ny, nt))) {
                        continue;
                    }
                    // edge conflict: another vehicle moves from (nx,ny) to (cur.x,cur.y) at same time
                    if (edgeRes.contains(MapfUtils.packEdge(nx, ny, cur.x, cur.y, nt))) {
                        continue;
                    }
                }

                int g = cur.g + 1;
                int h = MapfUtils.manhattan(new Pos(nx, ny), goal);
                open.add(new Node(nx, ny, nt, g, g + h, cur));
            }
        }
        return null;
    }

    private static void registerReservations(
            List<Step> path,
            Set<Long> vertexRes,
            Set<Long> edgeRes
    ) {
        for (int i = 0; i < path.size(); i++) {
            Step step = path.get(i);
            vertexRes.add(MapfUtils.packXYT(step.x(), step.y(), step.t()));
            if (i > 0) {
                Step prev = path.get(i - 1);
                if (prev.x() != step.x() || prev.y() != step.y()) {
                    edgeRes.add(MapfUtils.packEdge(prev.x(), prev.y(), step.x(), step.y(), step.t()));
                }
            }
        }
        // Reserve the final position for a buffer after the vehicle finishes
        if (!path.isEmpty()) {
            Step last = path.getLast();
            for (int extra = 1; extra <= 10; extra++) {
                vertexRes.add(MapfUtils.packXYT(last.x(), last.y(), last.t() + extra));
            }
        }
    }

    private static List<Step> reconstructPath(Node node, int startTime) {
        List<Step> reversed = new ArrayList<>();
        Node cursor = node;
        while (cursor != null) {
            Action action = Action.MOVE;
            if (cursor.parent != null && cursor.x == cursor.parent.x && cursor.y == cursor.parent.y) {
                action = Action.STOP;
            }
            reversed.add(new Step(cursor.x, cursor.y, cursor.t, action, null));
            cursor = cursor.parent;
        }
        java.util.Collections.reverse(reversed);
        if (!reversed.isEmpty() && reversed.getFirst().t() == startTime) {
            reversed.removeFirst();
        }
        return reversed;
    }

    private static final class Node {
        private final int x;
        private final int y;
        private final int t;
        private final int g;
        private final int f;
        private final Node parent;

        private Node(int x, int y, int t, int g, int f, Node parent) {
            this.x = x;
            this.y = y;
            this.t = t;
            this.g = g;
            this.f = f;
            this.parent = parent;
        }
    }
}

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

public final class NoConflictAStar {

    private static final List<Pos> DIRS = List.of(
            new Pos(0, 1),
            new Pos(1, 0),
            new Pos(0, -1),
            new Pos(-1, 0)
    );

    private NoConflictAStar() {
    }

    public static List<AlgoVehicle> run(List<List<String>> grid, List<AlgoVehicle> vehicles) {
        List<AlgoVehicle> planned = new ArrayList<>();
        for (AlgoVehicle vehicle : vehicles) {
            List<Step> path = new ArrayList<>();
            Pos current = vehicle.start();
            int t = 0;

            for (AlgoCarton carton : vehicle.job().cartons()) {
                Pos pickPos = GetPickPos.fromCarton(carton);
                List<Step> toPick = aStar(grid, current, pickPos, t);
                if (toPick == null) {
                    throw new IllegalStateException("No path to carton for vehicle " + vehicle.code());
                }
                path.addAll(toPick);
                t = path.isEmpty() ? t : path.get(path.size() - 1).t();
                current = pickPos;

                path.add(new Step(current.x(), current.y(), ++t, Action.PICK, new Pos(carton.x(), carton.y())));

                List<Step> toDrop = aStar(grid, current, vehicle.drop(), t);
                if (toDrop == null) {
                    throw new IllegalStateException("No path to drop for vehicle " + vehicle.code());
                }
                path.addAll(toDrop);
                t = path.get(path.size() - 1).t();
                current = vehicle.drop();
                path.add(new Step(current.x(), current.y(), ++t, Action.DROP, null));
            }

            List<Step> back = aStar(grid, current, vehicle.start(), t);
            if (back == null) {
                throw new IllegalStateException("No return path for vehicle " + vehicle.code());
            }
            path.addAll(back);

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

    private static List<Step> aStar(List<List<String>> grid, Pos start, Pos goal, int startTime) {
        PriorityQueue<Node> open = new PriorityQueue<>(Comparator.comparingInt(n -> n.f));
        Set<String> closed = new HashSet<>();
        open.add(new Node(start.x(), start.y(), startTime, 0, MapfUtils.manhattan(start, goal), null));

        while (!open.isEmpty()) {
            Node current = open.poll();
            String key = current.x + "," + current.y + "," + current.t;
            if (!closed.add(key)) {
                continue;
            }
            if (current.x == goal.x() && current.y == goal.y()) {
                return reconstructPath(current, startTime);
            }

            for (Pos dir : DIRS) {
                int nx = current.x + dir.x();
                int ny = current.y + dir.y();
                int nt = current.t + 1;
                if (MapfUtils.isBlocked(grid, nx, ny)) {
                    continue;
                }
                int g = current.g + 1;
                int h = MapfUtils.manhattan(new Pos(nx, ny), goal);
                open.add(new Node(nx, ny, nt, g, g + h, current));
            }
        }
        return null;
    }

    private static List<Step> reconstructPath(Node node, int startTime) {
        List<Step> reversed = new ArrayList<>();
        Node cursor = node;
        while (cursor != null) {
            reversed.add(new Step(cursor.x, cursor.y, cursor.t, Action.MOVE, null));
            cursor = cursor.parent;
        }
        java.util.Collections.reverse(reversed);
        if (!reversed.isEmpty() && reversed.get(0).t() == startTime) {
            reversed.remove(0);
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

package com.hmd.warehouseserver.algorithm.method;

import com.hmd.warehouseserver.algorithm.model.AlgoCarton;
import com.hmd.warehouseserver.algorithm.model.AlgoVehicle;
import com.hmd.warehouseserver.algorithm.model.Conflict;
import com.hmd.warehouseserver.algorithm.model.Constraint;
import com.hmd.warehouseserver.algorithm.model.Pos;
import com.hmd.warehouseserver.algorithm.model.Step;
import com.hmd.warehouseserver.vehicle.entity.Action;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.PriorityQueue;
import java.util.Set;

public final class Cbs {

    public static final int MAX_ITERATIONS = 500;
    private static final List<Pos> DIRS = List.of(
            new Pos(0, 1),
            new Pos(1, 0),
            new Pos(0, -1),
            new Pos(-1, 0),
            new Pos(0, 0)
    );

    private Cbs() {
    }

    public static RunResult run(List<List<String>> grid, List<AlgoVehicle> vehicles) {
        CBSNode root = new CBSNode(new HashMap<>(), new ArrayList<>());
        for (AlgoVehicle vehicle : vehicles) {
            MapfUtils.RouteResult vrr = buildCbsRoute(grid, vehicle, root.constraints);
            if (vrr == null) {
                throw new IllegalStateException("No feasible route for vehicle " + vehicle.code());
            }
            root.paths.put(vehicle.code(), vrr.route());
        }

        PriorityQueue<CBSNode> queue = new PriorityQueue<>(Comparator.comparingInt(CBSNode::cost));
        queue.offer(root);
        Set<String> visited = new HashSet<>();
        int iterations = 0;
        int conflictsResolved = 0;

        while (!queue.isEmpty() && iterations++ < MAX_ITERATIONS) {
            CBSNode node = queue.poll();
            String signature = node.constraintSignature();
            if (!visited.add(signature)) {
                continue;
            }

            Conflict conflict = MapfUtils.detectConflict(node.paths);
            if (conflict == null) {
                List<AlgoVehicle> solved = vehicles.stream()
                        .map(v -> new AlgoVehicle(v.code(), v.start(), v.drop(), v.job(), node.paths.get(v.code()), List.of()))
                        .toList();
                return new RunResult(solved, conflictsResolved, node.constraints.size());
            }

            for (String agent : List.of(conflict.vehicleA(), conflict.vehicleB())) {
                Constraint added = MapfUtils.createConstraint(conflict, agent, node.paths);
                if (node.constraints.contains(added)) {
                    continue;
                }
                List<Constraint> nextConstraints = new ArrayList<>(node.constraints);
                nextConstraints.add(added);

                Map<String, List<Step>> nextPaths = new HashMap<>(node.paths);
                AlgoVehicle target = vehicles.stream()
                        .filter(v -> Objects.equals(v.code(), agent))
                        .findFirst()
                        .orElseThrow();

                MapfUtils.RouteResult replanned = buildCbsRoute(grid, target, nextConstraints);
                if (replanned == null) {
                    continue;
                }
                conflictsResolved++;
                nextPaths.put(agent, replanned.route());
                queue.offer(new CBSNode(nextPaths, nextConstraints));
            }
        }

        throw new IllegalStateException("No conflict-free solution found within CBS iteration limit");
    }

    private static MapfUtils.RouteResult buildCbsRoute(
            List<List<String>> grid, AlgoVehicle vehicle, List<Constraint> constraints
    ) {
        return MapfUtils.buildVehicleRoute(vehicle, (start, goal, startTime) -> {
            List<Step> path = constrainedAStar(grid, start, goal, startTime, vehicle.code(), constraints);
            return new MapfUtils.SegmentResult(path, path == null ? 0 : path.size());
        });
    }

    private static List<Step> constrainedAStar(
            List<List<String>> grid,
            Pos start,
            Pos goal,
            int startTime,
            String vehicleCode,
            List<Constraint> constraints
    ) {
        PriorityQueue<Node> open = new PriorityQueue<>(Comparator.comparingInt(n -> n.f));
        Set<String> closed = new HashSet<>();
        open.add(new Node(start.x(), start.y(), startTime, 0, MapfUtils.manhattan(start, goal), null, Action.MOVE));

        while (!open.isEmpty()) {
            Node current = open.poll();
            String key = current.x + "," + current.y + "," + current.t;
            if (!closed.add(key)) {
                continue;
            }

            if (current.x == goal.x() && current.y == goal.y()) {
                return reconstruct(current, startTime);
            }

            for (Pos dir : DIRS) {
                int nx = current.x + dir.x();
                int ny = current.y + dir.y();
                int nt = current.t + 1;
                if (MapfUtils.isBlocked(grid, nx, ny)) {
                    continue;
                }
                if (MapfUtils.isConstrained(vehicleCode, constraints, current.x, current.y, nx, ny, nt)) {
                    continue;
                }
                Action action = (dir.x() == 0 && dir.y() == 0) ? Action.STOP : Action.MOVE;
                int g = current.g + 1;
                int h = MapfUtils.manhattan(new Pos(nx, ny), goal);
                open.add(new Node(nx, ny, nt, g, g + h, current, action));
            }
        }

        return null;
    }

    private static List<Step> reconstruct(Node end, int startTime) {
        List<Step> reversed = new ArrayList<>();
        Node cur = end;
        while (cur != null) {
            reversed.add(new Step(cur.x, cur.y, cur.t, cur.action, null));
            cur = cur.parent;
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
        private final Action action;

        private Node(int x, int y, int t, int g, int f, Node parent, Action action) {
            this.x = x;
            this.y = y;
            this.t = t;
            this.g = g;
            this.f = f;
            this.parent = parent;
            this.action = action;
        }
    }

    private static final class CBSNode {
        private final Map<String, List<Step>> paths;
        private final List<Constraint> constraints;

        private CBSNode(Map<String, List<Step>> paths, List<Constraint> constraints) {
            this.paths = paths;
            this.constraints = constraints;
        }

        private int cost() {
            return paths.values().stream().mapToInt(List::size).sum();
        }

        private String constraintSignature() {
            return constraints.stream()
                    .sorted(Comparator.comparing(Constraint::vehicleCode)
                            .thenComparingInt(Constraint::t)
                            .thenComparingInt(Constraint::x)
                            .thenComparingInt(Constraint::y)
                            .thenComparing(Constraint::edge))
                    .map(c -> c.vehicleCode() + ":" + c.t() + ":" + c.x() + ":" + c.y() + ":" + c.edge()
                            + ":" + c.fromX() + ":" + c.fromY() + ":" + c.toX() + ":" + c.toY())
                    .reduce((a, b) -> a + "|" + b)
                    .orElse("");
        }
    }

    public record RunResult(
            List<AlgoVehicle> vehicles,
            int conflictsResolved,
            int totalConstraintsAdded
    ) {
    }
}

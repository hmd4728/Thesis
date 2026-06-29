package com.hmd.warehouseserver.algorithm.method;

import com.hmd.warehouseserver.algorithm.model.Constraint;
import com.hmd.warehouseserver.algorithm.model.Pos;
import com.hmd.warehouseserver.algorithm.model.Step;
import com.hmd.warehouseserver.vehicle.entity.Action;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

/**
 * Focal A* low-level search with Conflict Avoidance Table (CAT).
 * <p>
 * Maintains two priority queues (OPEN sorted by {@code f = g + h}, FOCAL
 * sorted by conflict count with other agents) and returns both the path
 * and the per-segment lower bound {@code f_min}.
 * <p>
 * Extracted from {@link Eecbs} so that other high-level solvers
 * (e.g. ECBS, EECBS, bounded-suboptimal CBS variants) can share the
 * same low-level planner.
 */
public final class FocalAStar {

    static final int MAX_TIME_HORIZON = 2000;
    private static final int[][] DIRS = {
            {0, 1}, {1, 0}, {0, -1}, {-1, 0}, {0, 0}
    };

    private FocalAStar() {
    }


    public static FocalAStarResult search(
            List<List<String>> grid,
            Pos start,
            Pos goal,
            int startTime,
            String vehicleCode,
            List<Constraint> constraints,
            Map<Long, Integer> vertexCat,
            Map<Long, Integer> edgeCat,
            double w
    ) {
        if (start.equals(goal)) {
            return new FocalAStarResult(List.of(), 0);
        }

        PriorityQueue<LLNode> openByF = new PriorityQueue<>(
                Comparator.comparingInt((LLNode n) -> n.f)
                        .thenComparingInt(n -> n.numConflicts));
        PriorityQueue<LLNode> focalByD = new PriorityQueue<>(
                Comparator.comparingInt((LLNode n) -> n.numConflicts)
                        .thenComparingInt(n -> n.f));
        // bestG tracks the best g-value seen for each (x,y,t).
        // Replaces a simple closed set to allow reopening when a shorter
        // path is discovered after a suboptimal one was expanded via FOCAL.
        Map<Long, Integer> bestG = new HashMap<>();

        int h0 = MapfUtils.manhattan(start, goal);
        LLNode startNode = new LLNode(start.x(), start.y(), startTime, 0, h0, 0, null);
        openByF.add(startNode);
        focalByD.add(startNode);
        bestG.put(MapfUtils.packXYT(start.x(), start.y(), startTime), 0);
        int minFVal = startNode.f;

        while (!focalByD.isEmpty()) {
            // ── Update f_min from OPEN (skip stale) ──
            while (!openByF.isEmpty()) {
                LLNode top = openByF.peek();
                long topKey = MapfUtils.packXYT(top.x, top.y, top.t);
                if (top.g > bestG.getOrDefault(topKey, Integer.MAX_VALUE)) {
                    openByF.poll(); // stale — superseded by a better-g node
                } else {
                    break;
                }
            }
            if (openByF.isEmpty()) break;

            int newMinF = openByF.peek().f;
            if (newMinF > minFVal) {
                double oldBound = w * minFVal;
                double newBound = w * newMinF;
                for (LLNode n : openByF) {
                    long nKey = MapfUtils.packXYT(n.x, n.y, n.t);
                    if (n.g <= bestG.getOrDefault(nKey, Integer.MAX_VALUE)
                            && n.f > oldBound && n.f <= newBound) {
                        focalByD.add(n);
                    }
                }
                minFVal = newMinF;
            }

            // ── Pop from FOCAL (skip stale) ──
            LLNode cur;
            do {
                if (focalByD.isEmpty()) {
                    return new FocalAStarResult(null, minFVal);
                }
                cur = focalByD.poll();
            } while (cur.g > bestG.getOrDefault(MapfUtils.packXYT(cur.x, cur.y, cur.t), Integer.MAX_VALUE));

            // ── Goal check ──
            if (cur.x == goal.x() && cur.y == goal.y()) {
                return new FocalAStarResult(reconstructLLPath(cur, startTime), minFVal);
            }

            if (cur.t - startTime > MAX_TIME_HORIZON) continue;

            // ── Expand neighbors ──
            for (int[] dir : DIRS) {
                int nx = cur.x + dir[0];
                int ny = cur.y + dir[1];
                int nt = cur.t + 1;

                if (dir[0] != 0 || dir[1] != 0) {
                    if (MapfUtils.isBlocked(grid, nx, ny)) continue;
                }
                if (MapfUtils.isConstrained(vehicleCode, constraints, cur.x, cur.y, nx, ny, nt)) continue;

                int g = cur.g + 1;
                long nKey = MapfUtils.packXYT(nx, ny, nt);
                int prevBestG = bestG.getOrDefault(nKey, Integer.MAX_VALUE);
                if (g >= prevBestG) continue; // already found equal or shorter path
                bestG.put(nKey, g);

                int h = MapfUtils.manhattan(new Pos(nx, ny), goal);
                int f = g + h;

                // Conflict count from CAT (vertex + edge)
                int conflicts = cur.numConflicts
                        + vertexCat.getOrDefault(MapfUtils.packXYT(nx, ny, nt), 0);
                if (dir[0] != 0 || dir[1] != 0) {
                    conflicts += edgeCat.getOrDefault(
                            MapfUtils.packEdge(nx, ny, cur.x, cur.y, nt), 0);
                }

                LLNode next = new LLNode(nx, ny, nt, g, f, conflicts, cur);
                openByF.add(next);
                if (f <= w * minFVal) {
                    focalByD.add(next);
                }
            }
        }

        return new FocalAStarResult(null, minFVal);
    }


    private static List<Step> reconstructLLPath(LLNode end, int startTime) {
        List<Step> reversed = new ArrayList<>();
        LLNode cur = end;
        while (cur != null) {
            Action action = Action.MOVE;
            if (cur.parent != null && cur.x == cur.parent.x && cur.y == cur.parent.y) {
                action = Action.STOP;
            }
            reversed.add(new Step(cur.x, cur.y, cur.t, action, null));
            cur = cur.parent;
        }
        Collections.reverse(reversed);
        if (!reversed.isEmpty() && reversed.get(0).t() == startTime) {
            reversed.remove(0);
        }
        return reversed;
    }


    /** Low-level A* node for focal search. */
    static final class LLNode {
        final int x, y, t, g, f, numConflicts;
        final LLNode parent;

        LLNode(int x, int y, int t, int g, int f, int numConflicts, LLNode parent) {
            this.x = x;
            this.y = y;
            this.t = t;
            this.g = g;
            this.f = f;
            this.numConflicts = numConflicts;
            this.parent = parent;
        }
    }

    public record FocalAStarResult(List<Step> path, int fMin) {
    }
}

package com.hmd.warehouseserver.algorithm.method;

import com.hmd.warehouseserver.algorithm.model.AlgoVehicle;
import com.hmd.warehouseserver.algorithm.model.Conflict;
import com.hmd.warehouseserver.algorithm.model.Constraint;
import com.hmd.warehouseserver.algorithm.model.Step;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.PriorityQueue;

/**
 * EECBS — Explicit Estimation CBS (Li, Ruml &amp; Koenig, AAAI 2021).
 * <p>
 * Bounded-suboptimal MAPF solver that replaces ECBS's focal search with
 * Explicit Estimation Search (EES) on the high level, using three lists
 * (CLEANUP, OPEN, FOCAL) and online learning of an inadmissible heuristic
 * {@code h_hat} to estimate the cost-to-go of each CT node. The low level
 * uses focal A* with a Conflict Avoidance Table (CAT) — identical to ECBS.
 * <p>
 * Key algorithmic components:
 * <ul>
 *   <li><b>Three-list EES node selection</b>:
 *       CLEANUP sorted by admissible lower bound {@code lb},
 *       OPEN sorted by inadmissible estimate {@code f_hat},
 *       FOCAL sorted by conflict count {@code d} (distance-to-go).
 *       Selection: FOCAL if within bound, else OPEN if within bound,
 *       else CLEANUP to raise the lower bound.</li>
 *   <li><b>Online learning of h_hat</b>:
 *       Running averages of one-step distance error {@code ε_d} and
 *       cost error {@code ε_h} yield {@code h_hat(N) = d(N) / (1 − ε̄_d) · ε̄_h}.</li>
 *   <li><b>Low-level focal A* with CAT</b>:
 *       OPEN by {@code f = g + h}, FOCAL by conflict count with other agents.
 *       Returns both the path and the per-segment lower bound {@code f_min}.</li>
 *   <li><b>Relaxed bypassing</b>:
 *       If a child node has fewer conflicts and all its path costs are within
 *       {@code w · f_min_i}, the parent adopts the child's paths directly.</li>
 * </ul>
 *
 * @see <a href="https://arxiv.org/abs/2010.01367">EECBS paper</a>
 */
public final class Eecbs {

    public static final int MAX_HL_ITERATIONS = 2000;
    private static final double DEFAULT_W = 1.5;

    private Eecbs() {
    }

            
    public static RunResult run(List<List<String>> grid, List<AlgoVehicle> vehicles) {
        return run(grid, vehicles, DEFAULT_W);
    }

    /**
     * Run EECBS with explicit sub-optimality bound {@code w}.
     *
     * @param w sub-optimality factor (&ge; 1.0); solutions cost at most {@code w × optimal}
     */
    public static RunResult run(List<List<String>> grid, List<AlgoVehicle> vehicles, double w) {
        // ── Three high-level lists (EES) ──
        PriorityQueue<HLNode> cleanup = new PriorityQueue<>(HLNode.BY_LB);
        PriorityQueue<HLNode> open    = new PriorityQueue<>(HLNode.BY_FHAT);
        PriorityQueue<HLNode> focal   = new PriorityQueue<>(HLNode.BY_DOGO);

        // ── Online learning state ──
        double sumEpsD = 0;
        double sumEpsH = 0;
        int    errorSamples = 0;

        // ── Generate root CT node ──
        HLNode root = new HLNode();
        for (AlgoVehicle v : vehicles) {
            MapfUtils.RouteResult vrr = buildEecbsRoute(
                    grid, v, root.constraints, Map.of(), Map.of(), w);
            if (vrr == null) {
                throw new IllegalStateException("EECBS: no initial route for " + v.code());
            }
            root.paths.put(v.code(), vrr.route());
            root.fMins.put(v.code(), vrr.fMin());
        }
        root.recompute(0, 0, 0);
        pushNode(root, cleanup, open, focal, w, root.fHat);

        int costLB = root.lb;                // best admissible LB across CLEANUP
        int inadmLB = root.fHat;             // best f_hat across OPEN
        int conflictsResolved = 0;
        int iterations = 0;

        // ── Main high-level loop ──
        while (iterations++ < MAX_HL_ITERATIONS) {
            // Lazy-purge expanded/stale nodes from the heads of all three lists
            purge(cleanup);
            purge(open);
            purge(focal);
            if (cleanup.isEmpty()) break;

            // Update admissible lower bound from CLEANUP
            costLB = Math.max(costLB, cleanup.peek().lb);

            // Update inadmissible lower bound from OPEN and rebuild FOCAL
            if (!open.isEmpty()) {
                int newInadmLB = open.peek().fHat;
                if (newInadmLB != inadmLB) {
                    inadmLB = newInadmLB;
                    rebuildFocal(open, focal, w, inadmLB);
                }
            }

            // ── EES node selection ──
            HLNode sel = selectNode(cleanup, open, focal, w, costLB, inadmLB);
            if (sel == null) continue;
            sel.expanded = true;

            // Goal test
            if (sel.numConflicts == 0) {
                return buildResult(sel, vehicles, conflictsResolved);
            }

            // ── Expand with optional bypassing ──
            boolean bypassed;
            do {
                bypassed = false;
                Conflict conflict = MapfUtils.detectConflict(sel.paths);
                if (conflict == null) {
                    return buildResult(sel, vehicles, conflictsResolved);
                }

                List<HLNode> children = new ArrayList<>(2);
                for (String agent : List.of(conflict.vehicleA(), conflict.vehicleB())) {
                    Constraint added = MapfUtils.createConstraint(conflict, agent, sel.paths);
                    if (sel.constraints.contains(added)) continue;

                    List<Constraint> nextCons = new ArrayList<>(sel.constraints);
                    nextCons.add(added);

                    AlgoVehicle target = vehicles.stream()
                            .filter(av -> Objects.equals(av.code(), agent))
                            .findFirst().orElseThrow();

                    Map<String, List<Step>> nextPaths = new HashMap<>(sel.paths);
                    Map<String, Integer> nextFMins    = new HashMap<>(sel.fMins);

                    Map<Long, Integer> vertexCat = buildVertexCAT(nextPaths, agent);
                    Map<Long, Integer> edgeCat   = buildEdgeCAT(nextPaths, agent);

                    MapfUtils.RouteResult vrr = buildEecbsRoute(
                            grid, target, nextCons, vertexCat, edgeCat, w);
                    if (vrr == null) continue;

                    nextPaths.put(agent, vrr.route());
                    nextFMins.put(agent, vrr.fMin());

                    HLNode child = new HLNode();
                    child.paths       = nextPaths;
                    child.fMins       = nextFMins;
                    child.constraints = nextCons;

                    double edBar = errorSamples > 0 ? sumEpsD / errorSamples : 0;
                    double ehBar = errorSamples > 0 ? sumEpsH / errorSamples : 0;
                    child.recompute(edBar, ehBar, errorSamples);

                    children.add(child);
                    conflictsResolved++;
                }

                // ── Relaxed bypassing ──
                if (!sel.chosenFrom.equals("cleanup") && !children.isEmpty()) {
                    for (HLNode ch : children) {
                        if (ch.sumOfCosts <= w * costLB
                                && ch.numConflicts < sel.numConflicts
                                && allPathsWithinBound(ch, w)) {
                            // Adopt child paths into parent
                            sel.paths = ch.paths;
                            sel.fMins = ch.fMins;
                            double edBar = errorSamples > 0 ? sumEpsD / errorSamples : 0;
                            double ehBar = errorSamples > 0 ? sumEpsH / errorSamples : 0;
                            sel.recompute(edBar, ehBar, errorSamples);
                            bypassed = true;
                            break;
                        }
                    }
                    if (bypassed) continue; // retry with updated paths
                }

                // ── Update online heuristic errors ──
                if (!children.isEmpty()) {
                    HLNode bc = children.stream()
                            .min(Comparator.comparingInt((HLNode n) -> n.fHat)
                                    .thenComparingInt(n -> n.numConflicts))
                            .orElse(null);
                    if (bc != null) {
                        double epsD = bc.numConflicts - (sel.numConflicts - 1.0);
                        double epsH = bc.sumOfCosts   - (double) sel.sumOfCosts;
                        sumEpsD += epsD;
                        sumEpsH += epsH;
                        errorSamples++;
                    }
                }

                // Push children with refreshed h_hat
                double edBar = errorSamples > 0 ? sumEpsD / errorSamples : 0;
                double ehBar = errorSamples > 0 ? sumEpsH / errorSamples : 0;
                for (HLNode ch : children) {
                    ch.recompute(edBar, ehBar, errorSamples);
                    pushNode(ch, cleanup, open, focal, w, inadmLB);
                }
            } while (bypassed);
        }

        throw new IllegalStateException("EECBS: no conflict-free solution within " + MAX_HL_ITERATIONS + " iterations");
    }

            
    /**
     * EES node selection (Algorithm 1, lines 1-3 of the paper):
     * <ol>
     *   <li>If {@code cost(best_d) ≤ w · lb(best_lb)}, select from FOCAL</li>
     *   <li>Else if {@code cost(best_fhat) ≤ w · lb(best_lb)}, select from OPEN</li>
     *   <li>Else select from CLEANUP to raise the lower bound</li>
     * </ol>
     */
    private static HLNode selectNode(
            PriorityQueue<HLNode> cleanup,
            PriorityQueue<HLNode> open,
            PriorityQueue<HLNode> focal,
            double w, int costLB, int inadmLB
    ) {
        purge(focal);
        purge(open);
        purge(cleanup);

        double wTimesLB = w * costLB;

        // 1. Try FOCAL (best by distance-to-go)
        if (!focal.isEmpty() && focal.peek().sumOfCosts <= wTimesLB) {
            HLNode n = focal.poll();
            n.chosenFrom = "focal";
            return n;
        }

        // 2. Try OPEN (best by f_hat)
        if (!open.isEmpty() && open.peek().sumOfCosts <= wTimesLB) {
            HLNode n = open.poll();
            n.chosenFrom = "open";
            return n;
        }

        // 3. CLEANUP (best by lb — raises the lower bound)
        if (!cleanup.isEmpty()) {
            HLNode n = cleanup.poll();
            n.chosenFrom = "cleanup";
            return n;
        }

        return null;
    }

    private static void pushNode(
            HLNode node,
            PriorityQueue<HLNode> cleanup,
            PriorityQueue<HLNode> open,
            PriorityQueue<HLNode> focal,
            double w, int inadmLB
    ) {
        cleanup.add(node);
        open.add(node);
        if (node.fHat <= w * inadmLB) {
            focal.add(node);
        }
    }

    private static void rebuildFocal(
            PriorityQueue<HLNode> open,
            PriorityQueue<HLNode> focal,
            double w, int inadmLB
    ) {
        focal.clear();
        double bound = w * inadmLB;
        for (HLNode n : open) {
            if (!n.expanded && n.fHat <= bound) {
                focal.add(n);
            }
        }
    }

    private static void purge(PriorityQueue<HLNode> pq) {
        while (!pq.isEmpty() && pq.peek().expanded) {
            pq.poll();
        }
    }

    private static boolean allPathsWithinBound(HLNode node, double w) {
        for (var entry : node.paths.entrySet()) {
            int pathCost = entry.getValue().size();
            int fMin = node.fMins.getOrDefault(entry.getKey(), 0);
            if (fMin > 0 && pathCost > w * fMin) {
                return false;
            }
        }
        return true;
    }

    private static RunResult buildResult(HLNode node, List<AlgoVehicle> vehicles, int conflictsResolved) {
        List<AlgoVehicle> solved = vehicles.stream()
                .map(v -> new AlgoVehicle(
                        v.code(), v.start(), v.drop(), v.job(),
                        node.paths.get(v.code()), List.of()))
                .toList();
        return new RunResult(solved, conflictsResolved, node.constraints.size());
    }

            
    private static MapfUtils.RouteResult buildEecbsRoute(
            List<List<String>> grid,
            AlgoVehicle vehicle,
            List<Constraint> constraints,
            Map<Long, Integer> vertexCat,
            Map<Long, Integer> edgeCat,
            double w
    ) {
        return MapfUtils.buildVehicleRoute(vehicle, (start, goal, startTime) -> {
            FocalAStar.FocalAStarResult r = FocalAStar.search(
                    grid, start, goal, startTime, vehicle.code(),
                    constraints, vertexCat, edgeCat, w);
            return new MapfUtils.SegmentResult(r.path(), r.fMin());
        });
    }

            
    private static Map<Long, Integer> buildVertexCAT(Map<String, List<Step>> paths, String excludeAgent) {
        Map<Long, Integer> cat = new HashMap<>();
        for (var entry : paths.entrySet()) {
            if (entry.getKey().equals(excludeAgent)) continue;
            for (Step step : entry.getValue()) {
                cat.merge(MapfUtils.packXYT(step.x(), step.y(), step.t()), 1, Integer::sum);
            }
        }
        return cat;
    }

    private static Map<Long, Integer> buildEdgeCAT(Map<String, List<Step>> paths, String excludeAgent) {
        Map<Long, Integer> cat = new HashMap<>();
        for (var entry : paths.entrySet()) {
            if (entry.getKey().equals(excludeAgent)) continue;
            List<Step> path = entry.getValue();
            for (int i = 1; i < path.size(); i++) {
                Step prev = path.get(i - 1);
                Step curr = path.get(i);
                if (prev.x() != curr.x() || prev.y() != curr.y()) {
                    cat.merge(MapfUtils.packEdge(prev.x(), prev.y(), curr.x(), curr.y(), curr.t()), 1, Integer::sum);
                }
            }
        }
        return cat;
    }



            
    /**
     * High-level CT node for the EES search.
     */
    private static final class HLNode {
        /** Admissible LB comparator (CLEANUP): by {@code lb = Σ f_min_i}. */
        static final Comparator<HLNode> BY_LB =
                Comparator.comparingInt((HLNode n) -> n.lb)
                        .thenComparingInt(n -> n.numConflicts)
                        .thenComparingInt(n -> n.id);

        /** Inadmissible estimate comparator (OPEN): by {@code f_hat = sumOfCosts + costToGo}. */
        static final Comparator<HLNode> BY_FHAT =
                Comparator.comparingInt((HLNode n) -> n.fHat)
                        .thenComparingInt(n -> n.numConflicts)
                        .thenComparingInt(n -> n.id);

        /** Distance-to-go comparator (FOCAL): by conflict count {@code d}. */
        static final Comparator<HLNode> BY_DOGO =
                Comparator.comparingInt((HLNode n) -> n.numConflicts)
                        .thenComparingInt(n -> n.fHat)
                        .thenComparingInt(n -> n.id);

        private static final java.util.concurrent.atomic.AtomicInteger ID_SEQ = new java.util.concurrent.atomic.AtomicInteger();

        final int id = ID_SEQ.getAndIncrement();

        Map<String, List<Step>> paths       = new HashMap<>();
        Map<String, Integer>    fMins       = new HashMap<>();
        List<Constraint>        constraints = new ArrayList<>();

        int lb;              // Σ f_min_i  (admissible lower bound on optimal SoC)
        int sumOfCosts;      // Σ |path_i| (actual sum of costs)
        int numConflicts;    // number of pairwise conflicts (distance-to-go d)
        int costToGo;        // h_hat (inadmissible cost-to-go estimate)
        int fHat;            // sumOfCosts + costToGo

        boolean expanded;
        String chosenFrom = "";

        void recompute(double epsDBar, double epsHBar, int errorSamples) {
            lb = fMins.values().stream().mapToInt(Integer::intValue).sum();
            sumOfCosts = paths.values().stream().mapToInt(List::size).sum();
            numConflicts = MapfUtils.countPairwiseConflicts(paths);

            // Cardinal-pair admissible heuristic: count agent pairs where both
            // paths are at their lower bound AND the pair has at least one conflict.
            // Each such pair requires at least 1 cost increase to resolve.
            int hAdmissible = 0;
            List<String> agents = new ArrayList<>(paths.keySet());
            for (int i = 0; i < agents.size(); i++) {
                String ai = agents.get(i);
                int costI = paths.get(ai).size();
                int fMinI = fMins.getOrDefault(ai, 0);
                if (fMinI <= 0 || costI != fMinI) continue;
                for (int j = i + 1; j < agents.size(); j++) {
                    String aj = agents.get(j);
                    int costJ = paths.get(aj).size();
                    int fMinJ = fMins.getOrDefault(aj, 0);
                    if (fMinJ <= 0 || costJ != fMinJ) continue;
                    if (MapfUtils.hasPairwiseConflict(paths.get(ai), paths.get(aj))) {
                        hAdmissible++;
                    }
                }
            }
            lb += hAdmissible;

            if (errorSamples > 0 && epsDBar < 1.0 && epsHBar > 0) {
                costToGo = Math.max(0, (int) Math.ceil(numConflicts / (1.0 - epsDBar) * epsHBar));
            } else {
                costToGo = 0;
            }
            fHat = sumOfCosts + costToGo;
            // Guarantee fHat >= lb (C++ reference line 90-91)
            if (fHat < lb) {
                costToGo = lb - sumOfCosts;
                fHat = lb;
            }
        }
    }


    public record RunResult(
            List<AlgoVehicle> vehicles,
            int conflictsResolved,
            int totalConstraintsAdded
    ) {
    }
}

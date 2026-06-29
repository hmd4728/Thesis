package com.hmd.warehouseserver.algorithm.method;

import com.hmd.warehouseserver.algorithm.model.AlgoCarton;
import com.hmd.warehouseserver.algorithm.model.AlgoJob;
import com.hmd.warehouseserver.algorithm.model.Pos;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeSet;

/**
 * LKH-3-inspired mTSP solver for joint AGV assignment and pick sequencing.
 * Minimises the longest tour (min-max makespan) across {@code k} vehicles.
 *
 * <p>Approach (Helsgott 2017, simplified Java port):
 * <ol>
 *   <li>Transform mTSP → TSP via depot-copy method (Bektas 2006):
 *       nodes 0…n−1 = cartons, n…n+k−1 = depot copies.</li>
 *   <li>Greedy nearest-neighbour initial tour with balanced depot insertion.</li>
 *   <li>Iterative improvement: 2-opt + or-opt (1–3 segment relocation).</li>
 *   <li>Inter-vehicle balance phase targeting min-max objective.</li>
 *   <li>Double-bridge perturbation between trials.</li>
 *   <li>Best-of-{@code RUNS} independent restarts.</li>
 * </ol>
 *
 * <p>Tour cost model per vehicle mirrors the MAPF route builder:
 * {@code depot → pick(c₁) → drop → pick(c₂) → drop → … → depot}.
 *
 * <p>Distance metric: cached obstacle-aware shortest path on the warehouse
 * grid when a grid is supplied; otherwise Manhattan fallback. Costs use
 * reachable pick positions next to shelves rather than blocked carton shelf
 * cells.
 */
public final class Lkh3Solver {

    /** Independent restart count. */
    static final int RUNS = 5;
    /** Perturbation trials per run. */
    static final int MAX_TRIALS = 10;
    /** Consecutive non-improving trials before early stop. */
    static final int STALE_LIMIT = 3;
    /** Max balance iterations. */
    static final int MAX_BALANCE_ITER = 100;
    /** Fixed PICK + DROP action cost used by MAPF route construction. */
    static final int SERVICE_STEPS_PER_CARTON = 2;
    /** Candidate-set width for LKH-style restricted neighborhoods. */
    static final int MAX_CANDIDATES = 8;

    private Lkh3Solver() {}

    // ── Public API ──────────────────────────────────────────────

    /**
     * Solves the min-max mTSP: assigns cartons to vehicles and sequences
     * picks so the longest tour is minimised.
     *
     * @param cartons    pick locations
     * @param numVehicles number of AGVs
     * @param depot      common vehicle start/end position
     * @param drop       drop-zone position
     * @return one {@link AlgoJob} per vehicle (padded with empty jobs if
     *         {@code numVehicles > cartons.size()})
     */
    public static List<AlgoJob> solve(
            List<AlgoCarton> cartons, int numVehicles, Pos depot, Pos drop) {
        List<Pos> depots = Collections.nCopies(Math.max(numVehicles, 0), depot);
        return solve(cartons, depots, drop, null);
    }

    /**
     * Solves the min-max mTSP with each vehicle's actual start/end position.
     * When a grid is supplied, movement costs use cached obstacle-aware
     * shortest paths. Without a grid, costs fall back to Manhattan distance.
     */
    public static List<AlgoJob> solve(
            List<AlgoCarton> cartons,
            List<Pos> depots,
            Pos drop,
            List<List<String>> grid) {
        return solve(cartons, depots, Collections.nCopies(depots == null ? 0 : depots.size(), drop), grid);
    }

    public static List<AlgoJob> solve(
            List<AlgoCarton> cartons,
            List<Pos> depots,
            List<Pos> drops,
            List<List<String>> grid) {

        int numVehicles = depots == null ? 0 : depots.size();
        if (cartons == null || cartons.isEmpty() || numVehicles <= 0) {
            return Collections.nCopies(Math.max(numVehicles, 0), new AlgoJob(List.of()));
        }

        int n = cartons.size();
        int k = Math.min(numVehicles, n);
        DistanceModel distance = new DistanceModel(cartons, depots.subList(0, k), drops.subList(0, k), grid);

        int[] bestTour = null;
        Objective bestObj = Objective.worst();

        for (int run = 0; run < RUNS; run++) {
            Random rng = new Random(run * 31L + 7);

            int[][] candidates = buildCandidateLists(n, distance);

            int[] tour = greedyTour(n, k, distance);
            tour = improve(tour, n, k, distance, candidates);
            tour = balance(tour, n, k, distance);

            int stale = 0;
            for (int trial = 0; trial < MAX_TRIALS && stale < STALE_LIMIT; trial++) {
                int[] perturbed = repairEmptyRoutes(doubleBridge(tour, rng), n);
                int[] improved = improve(perturbed, n, k, distance, candidates);
                improved = balance(improved, n, k, distance);

                if (objective(improved, n, k, distance)
                        .isBetterThan(objective(tour, n, k, distance))) {
                    tour = improved;
                    stale = 0;
                } else {
                    stale++;
                }
            }

            Objective obj = objective(tour, n, k, distance);
            if (obj.isBetterThan(bestObj)) {
                bestObj = obj;
                bestTour = tour.clone();
            }
        }

        return toJobs(splitAtDepotsById(bestTour, n, k), cartons, numVehicles);
    }

    // ── Distance ────────────────────────────────────────────────

    /**
     * Directed edge cost in the mTSP tour.
     * <ul>
     *   <li>depot→depot: 0 (free transition between vehicles)</li>
     *   <li>depot→carton: depot→pick(carton)→drop plus PICK/DROP actions</li>
     *   <li>carton→depot: drop→depot</li>
     *   <li>carton→carton: drop→pick(next)→drop plus PICK/DROP actions</li>
     * </ul>
     */
    static int edgeCost(int from, int to,
                        List<AlgoCarton> cartons, int n, Pos depot, Pos drop) {
        return edgeCost(from, to, cartons, n, depot, drop, drop);
    }

    static int edgeCost(int from, int to,
                        List<AlgoCarton> cartons, int n, Pos depot, Pos drop, Pos returnDrop) {
        boolean fd = from >= n, td = to >= n;
        if (fd && td) return 0;
        if (td) return manhattan(drop, depot);

        Pos pick = pickPos(cartons.get(to));
        Pos origin = fd ? depot : drop;
        return manhattan(origin, pick)
                + manhattan(pick, returnDrop)
                + SERVICE_STEPS_PER_CARTON;
    }

    static int manhattan(Pos a, Pos b) {
        return Math.abs(a.x() - b.x()) + Math.abs(a.y() - b.y());
    }

    // ── Objective ───────────────────────────────────────────────

    /**
     * Combined objective: min-max (primary) + min-sum (tiebreaker).
     * This mirrors LKH-3's penalty/cost ordering for MINMAX mTSP: first
     * minimise the longest route, then use total route cost as the tie-breaker.
     */
    static Objective objective(int[] tour, int n,
                               List<AlgoCarton> cartons, Pos depot, Pos drop) {
        int k = Math.max(1, tour.length - n);
        return objective(tour, n, k, new DistanceModel(
                cartons, Collections.nCopies(k, depot), drop, null));
    }

    static Objective objective(List<List<Integer>> subs,
                               List<AlgoCarton> cartons, Pos depot, Pos drop) {
        return objective(subs, new DistanceModel(
                cartons, Collections.nCopies(subs.size(), depot), drop, null));
    }

    private static Objective objective(int[] tour, int n, int k, DistanceModel distance) {
        return objective(splitAtDepotsById(tour, n, k), distance);
    }

    private static Objective objective(List<List<Integer>> routes, DistanceModel distance) {
        long maxCost = 0;
        long total = 0;
        for (int routeIndex = 0; routeIndex < routes.size(); routeIndex++) {
            long c = distance.subTourCost(routeIndex, routes.get(routeIndex));
            if (c > maxCost) maxCost = c;
            total += c;
        }
        return new Objective(maxCost, total);
    }

    record Objective(long maxCost, long totalCost) {
        static Objective worst() {
            return new Objective(Long.MAX_VALUE, Long.MAX_VALUE);
        }

        boolean isBetterThan(Objective other) {
            return maxCost < other.maxCost
                    || (maxCost == other.maxCost && totalCost < other.totalCost);
        }
    }

    /** Cost of one vehicle route: depot → pick/drop per carton → depot. */
    static long subTourCost(List<Integer> indices,
                            List<AlgoCarton> cartons, Pos depot, Pos drop) {
        if (indices.isEmpty()) return 0;
        long cost = 0;
        Pos cur = depot;
        for (int idx : indices) {
            Pos pick = pickPos(cartons.get(idx));
            cost += manhattan(cur, pick);
            cost += manhattan(pick, drop);
            cost += SERVICE_STEPS_PER_CARTON;
            cur = drop;
        }
        cost += manhattan(cur, depot);
        return cost;
    }

    /** Sum of all directed edge costs around the circular tour. */
    static long totalDirectedCost(int[] tour,
                                  List<AlgoCarton> cartons, int n,
                                  Pos depot, Pos drop) {
        long cost = 0;
        int len = tour.length;
        for (int i = 0; i < len; i++) {
            cost += edgeCost(tour[i], tour[(i + 1) % len],
                             cartons, n, depot, drop);
        }
        return cost;
    }

    static int obstacleAwareDistance(List<List<String>> grid, Pos start, Pos goal) {
        if (grid == null || grid.isEmpty()) {
            return manhattan(start, goal);
        }
        if (start.equals(goal)) {
            return 0;
        }

        int height = grid.size();
        int width = grid.get(0).size();
        boolean[][] seen = new boolean[height][width];
        ArrayDeque<SearchNode> queue = new ArrayDeque<>();
        if (start.y() < 0 || start.x() < 0 || start.y() >= height || start.x() >= width) {
            return unreachablePenalty(start, goal);
        }

        queue.add(new SearchNode(start.x(), start.y(), 0));
        seen[start.y()][start.x()] = true;

        int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        while (!queue.isEmpty()) {
            SearchNode current = queue.removeFirst();
            for (int[] dir : dirs) {
                int nx = current.x + dir[0];
                int ny = current.y + dir[1];
                if (ny < 0 || nx < 0 || ny >= height || nx >= width || seen[ny][nx]) {
                    continue;
                }
                Pos next = new Pos(nx, ny);
                if (!next.equals(goal) && MapfUtils.isBlocked(grid, nx, ny)) {
                    continue;
                }
                if (next.equals(goal)) {
                    return current.distance + 1;
                }
                seen[ny][nx] = true;
                queue.addLast(new SearchNode(nx, ny, current.distance + 1));
            }
        }
        return unreachablePenalty(start, goal);
    }

    private static int unreachablePenalty(Pos start, Pos goal) {
        return 1_000_000 + manhattan(start, goal);
    }

    private record SearchNode(int x, int y, int distance) {}

    // ── Tour splitting ──────────────────────────────────────────

    /** Split circular tour at depot copies → list of carton-index lists. */
    static List<List<Integer>> splitAtDepots(int[] tour, int n) {
        int start = -1;
        for (int i = 0; i < tour.length; i++) {
            if (tour[i] >= n) { start = i; break; }
        }
        if (start < 0) {
            return List.of(Arrays.stream(tour).boxed().toList());
        }

        List<List<Integer>> result = new ArrayList<>();
        List<Integer> current = null;
        for (int offset = 0; offset < tour.length; offset++) {
            int node = tour[(start + offset) % tour.length];
            if (node >= n) {
                current = new ArrayList<>();
                result.add(current);
            } else {
                current.add(node);
            }
        }
        return result;
    }

    static List<List<Integer>> splitAtDepotsById(int[] tour, int n, int k) {
        List<List<Integer>> routes = emptyRoutes(k);
        int start = -1;
        for (int i = 0; i < tour.length; i++) {
            if (tour[i] >= n) {
                start = i;
                break;
            }
        }
        if (start < 0) {
            routes.get(0).addAll(Arrays.stream(tour).boxed().toList());
            return routes;
        }

        List<Integer> current = routes.get(Math.min(tour[start] - n, k - 1));
        for (int offset = 1; offset < tour.length; offset++) {
            int node = tour[(start + offset) % tour.length];
            if (node >= n) {
                current = routes.get(Math.min(node - n, k - 1));
            } else {
                current.add(node);
            }
        }
        return routes;
    }

    /** Convert sub-tour index lists to AlgoJobs; pad to numVehicles. */
    static List<AlgoJob> toJobs(List<List<Integer>> subs,
                                List<AlgoCarton> cartons, int numVehicles) {
        List<AlgoJob> jobs = new ArrayList<>();
        for (List<Integer> sub : subs) {
            jobs.add(new AlgoJob(sub.stream().map(cartons::get).toList()));
        }
        while (jobs.size() < numVehicles) {
            jobs.add(new AlgoJob(List.of()));
        }
        return jobs;
    }

    // ── Greedy construction ─────────────────────────────────────

    /**
     * Soylu/LKH-style greedy mTSP construction. Each unassigned carton is
     * inserted into the route/position that gives the best lexicographic
     * min-max objective, with deterministic nearest-first processing.
     */
    static int[] greedyTour(int n, int k, List<AlgoCarton> cartons, Pos depot, Pos drop) {
        return greedyTour(n, k, new DistanceModel(
                cartons, Collections.nCopies(k, depot), drop, null));
    }

    static int[] greedyTour(int n, int k, DistanceModel distance) {
        List<List<Integer>> routes = emptyRoutes(k);
        List<Integer> unassigned = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            unassigned.add(i);
        }
        unassigned.sort(Comparator
                .comparingInt((Integer i) -> initialRank(i, distance))
                .thenComparingInt(Integer::intValue));

        for (int carton : unassigned) {
            Objective bestObj = Objective.worst();
            int bestRoute = 0;
            int bestPos = 0;
            for (int r = 0; r < routes.size(); r++) {
                List<Integer> route = routes.get(r);
                for (int pos = 0; pos <= route.size(); pos++) {
                    List<List<Integer>> candidate = copyRoutes(routes);
                    candidate.get(r).add(pos, carton);
                    Objective obj = objective(candidate, distance);
                    if (obj.isBetterThan(bestObj)) {
                        bestObj = obj;
                        bestRoute = r;
                        bestPos = pos;
                    }
                }
            }
            routes.get(bestRoute).add(bestPos, carton);
        }
        return rebuildTour(routes, n);
    }

    // ── Iterative improvement ───────────────────────────────────

    /**
     * Alternating 2-opt and or-opt until no further improvement in the
     * lexicographic min-max objective.
     */
    static int[] improve(int[] tour, int n,
                         List<AlgoCarton> cartons, Pos depot, Pos drop, int[][] candidates) {
        int k = Math.max(1, tour.length - n);
        return improve(tour, n, k, new DistanceModel(
                cartons, Collections.nCopies(k, depot), drop, null), candidates);
    }

    static int[] improve(int[] tour, int n, int k, DistanceModel distance, int[][] candidates) {
        int[] t = tour.clone();
        boolean changed = true;
        while (changed) {
            changed = false;
            while (routeRelocatePass(t, n, k, distance, candidates)) changed = true;
            while (routeSwapPass(t, n, k, distance, candidates)) changed = true;
            while (twoOptPass(t, n, k, distance)) changed = true;
            while (orOptPass(t, n, k, distance))  changed = true;
            while (windowKOptPass(t, n, k, distance)) changed = true;
        }
        return t;
    }

    private static int[][] buildCandidateLists(int n, List<AlgoCarton> cartons, Pos depot, Pos drop) {
        return buildCandidateLists(n, new DistanceModel(
                cartons, Collections.nCopies(Math.max(1, n), depot), drop, null));
    }

    private static int[][] buildCandidateLists(int n, DistanceModel distance) {
        int width = Math.min(MAX_CANDIDATES, Math.max(0, n - 1));
        int[][] candidates = new int[n][width];
        for (int i = 0; i < n; i++) {
            final int from = i;
            List<Integer> nearest = new ArrayList<>();
            for (int j = 0; j < n; j++) {
                if (j != i) nearest.add(j);
            }
            nearest.sort(Comparator
                    .comparingInt((Integer to) -> transitionCost(from, to, distance))
                    .thenComparingInt(Integer::intValue));
            for (int c = 0; c < width; c++) {
                candidates[i][c] = nearest.get(c);
            }
        }
        return candidates;
    }

    private static int initialRank(int carton, List<AlgoCarton> cartons, Pos depot, Pos drop) {
        return initialRank(carton, new DistanceModel(cartons, List.of(depot), drop, null));
    }

    private static int initialRank(int carton, DistanceModel distance) {
        return distance.initialRank(carton);
    }

    private static int transitionCost(int from, int to, List<AlgoCarton> cartons, Pos depot, Pos drop) {
        return transitionCost(from, to, new DistanceModel(cartons, List.of(depot), drop, null));
    }

    private static int transitionCost(int from, int to, DistanceModel distance) {
        return distance.transitionCost(from, to);
    }

    private static boolean isCandidateNeighbor(int a, int b, int[][] candidates) {
        if (a < 0 || b < 0 || candidates.length == 0) return true;
        for (int c : candidates[a]) {
            if (c == b) return true;
        }
        for (int c : candidates[b]) {
            if (c == a) return true;
        }
        return false;
    }

    // ── LKH-style route exchanges ───────────────────────────────

    static boolean routeRelocatePass(int[] tour, int n,
                                     List<AlgoCarton> cartons, Pos depot, Pos drop,
                                     int[][] candidates) {
        int k = Math.max(1, tour.length - n);
        return routeRelocatePass(tour, n, k, new DistanceModel(
                cartons, Collections.nCopies(k, depot), drop, null), candidates);
    }

    static boolean routeRelocatePass(int[] tour, int n, int k, DistanceModel distance, int[][] candidates) {
        List<List<Integer>> routes = splitAtDepotsById(tour, n, k);
        Objective current = objective(routes, distance);

        for (int fromRoute = 0; fromRoute < routes.size(); fromRoute++) {
            List<Integer> source = routes.get(fromRoute);
            if (source.size() <= 1) {
                continue;
            }
            for (int fromPos = 0; fromPos < source.size(); fromPos++) {
                int carton = source.get(fromPos);
                for (int toRoute = 0; toRoute < routes.size(); toRoute++) {
                    List<Integer> target = routes.get(toRoute);
                    for (int toPos = 0; toPos <= target.size(); toPos++) {
                        if (fromRoute == toRoute && (toPos == fromPos || toPos == fromPos + 1)) {
                            continue;
                        }
                        if (!isCandidateInsertion(carton, target, toPos, candidates)) {
                            continue;
                        }

                        List<List<Integer>> candidate = copyRoutes(routes);
                        int moved = candidate.get(fromRoute).remove(fromPos);
                        int adjustedPos = toPos;
                        if (fromRoute == toRoute && toPos > fromPos) {
                            adjustedPos--;
                        }
                        candidate.get(toRoute).add(adjustedPos, moved);

                        if (objective(candidate, distance).isBetterThan(current)) {
                            replaceTour(tour, rebuildTour(candidate, n));
                            return true;
                        }
                    }
                }
            }
        }
        return false;
    }

    static boolean routeSwapPass(int[] tour, int n,
                                 List<AlgoCarton> cartons, Pos depot, Pos drop,
                                 int[][] candidates) {
        int k = Math.max(1, tour.length - n);
        return routeSwapPass(tour, n, k, new DistanceModel(
                cartons, Collections.nCopies(k, depot), drop, null), candidates);
    }

    static boolean routeSwapPass(int[] tour, int n, int k, DistanceModel distance, int[][] candidates) {
        List<List<Integer>> routes = splitAtDepotsById(tour, n, k);
        Objective current = objective(routes, distance);

        for (int r1 = 0; r1 < routes.size(); r1++) {
            for (int p1 = 0; p1 < routes.get(r1).size(); p1++) {
                int c1 = routes.get(r1).get(p1);
                for (int r2 = r1; r2 < routes.size(); r2++) {
                    int startP2 = r1 == r2 ? p1 + 1 : 0;
                    for (int p2 = startP2; p2 < routes.get(r2).size(); p2++) {
                        int c2 = routes.get(r2).get(p2);
                        if (!isCandidateNeighbor(c1, c2, candidates)) {
                            continue;
                        }

                        List<List<Integer>> candidate = copyRoutes(routes);
                        candidate.get(r1).set(p1, c2);
                        candidate.get(r2).set(p2, c1);

                        if (objective(candidate, distance).isBetterThan(current)) {
                            replaceTour(tour, rebuildTour(candidate, n));
                            return true;
                        }
                    }
                }
            }
        }
        return false;
    }

    static boolean windowKOptPass(int[] tour, int n,
                                  List<AlgoCarton> cartons, Pos depot, Pos drop) {
        int k = Math.max(1, tour.length - n);
        return windowKOptPass(tour, n, k, new DistanceModel(
                cartons, Collections.nCopies(k, depot), drop, null));
    }

    static boolean windowKOptPass(int[] tour, int n, int k, DistanceModel distance) {
        List<List<Integer>> routes = splitAtDepotsById(tour, n, k);
        Objective current = objective(routes, distance);

        for (int r = 0; r < routes.size(); r++) {
            List<Integer> route = routes.get(r);
            int maxWindow = Math.min(5, route.size());
            for (int window = 3; window <= maxWindow; window++) {
                for (int start = 0; start <= route.size() - window; start++) {
                    List<Integer> segment = new ArrayList<>(route.subList(start, start + window));
                    List<List<Integer>> permutations = new ArrayList<>();
                    permute(segment, 0, permutations);

                    for (List<Integer> permutation : permutations) {
                        if (permutation.equals(segment)) {
                            continue;
                        }
                        List<List<Integer>> candidate = copyRoutes(routes);
                        List<Integer> changedRoute = candidate.get(r);
                        for (int i = 0; i < window; i++) {
                            changedRoute.set(start + i, permutation.get(i));
                        }
                        if (objective(candidate, distance).isBetterThan(current)) {
                            replaceTour(tour, rebuildTour(candidate, n));
                            return true;
                        }
                    }
                }
            }
        }
        return false;
    }

    private static boolean isCandidateInsertion(
            int carton, List<Integer> route, int pos, int[][] candidates) {
        if (route.isEmpty()) return true;
        int prev = pos > 0 ? route.get(pos - 1) : -1;
        int next = pos < route.size() ? route.get(pos) : -1;
        return isCandidateNeighbor(carton, prev, candidates)
                || isCandidateNeighbor(carton, next, candidates);
    }

    private static void permute(List<Integer> values, int index, List<List<Integer>> result) {
        if (index == values.size()) {
            result.add(new ArrayList<>(values));
            return;
        }
        for (int i = index; i < values.size(); i++) {
            Collections.swap(values, index, i);
            permute(values, index + 1, result);
            Collections.swap(values, index, i);
        }
    }

    private static List<List<Integer>> emptyRoutes(int k) {
        List<List<Integer>> routes = new ArrayList<>();
        for (int i = 0; i < k; i++) {
            routes.add(new ArrayList<>());
        }
        return routes;
    }

    private static List<List<Integer>> copyRoutes(List<List<Integer>> routes) {
        List<List<Integer>> copy = new ArrayList<>();
        for (List<Integer> route : routes) {
            copy.add(new ArrayList<>(route));
        }
        return copy;
    }

    private static void replaceTour(int[] target, int[] source) {
        System.arraycopy(source, 0, target, 0, target.length);
    }

    // ── 2-opt ───────────────────────────────────────────────────

    /**
     * First-improvement 2-opt scan. Reverses segment [i+1 … j] when the
     * lexicographic min-max objective improves.
     *
     * @return true if an improving move was applied
     */
    static boolean twoOptPass(int[] tour, int n,
                              List<AlgoCarton> cartons, Pos depot, Pos drop) {
        int k = Math.max(1, tour.length - n);
        return twoOptPass(tour, n, k, new DistanceModel(
                cartons, Collections.nCopies(k, depot), drop, null));
    }

    static boolean twoOptPass(int[] tour, int n, int k, DistanceModel distance) {
        int len = tour.length;
        for (int i = 0; i < len - 2; i++) {
            for (int j = i + 2; j < len; j++) {
                int[] candidate = tour.clone();
                reverse(candidate, i + 1, j);
                if (hasEmptyRoute(candidate, n)) {
                    continue;
                }
                if (objective(candidate, n, k, distance)
                        .isBetterThan(objective(tour, n, k, distance))) {
                    System.arraycopy(candidate, 0, tour, 0, len);
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Gain of reversing segment [i+1 … j]. Accounts for asymmetric depot
     * edges by summing the forward-minus-backward cost delta of each
     * internal edge.
     */
    static long twoOptGain(int[] tour, int i, int j,
                           List<AlgoCarton> cartons, int n,
                           Pos depot, Pos drop) {
        int len = tour.length;
        int a = tour[i], b = tour[i + 1];
        int c = tour[j], d = tour[(j + 1) % len];

        long gain = (long) edgeCost(a, b, cartons, n, depot, drop)
                  + edgeCost(c, d, cartons, n, depot, drop)
                  - edgeCost(a, c, cartons, n, depot, drop)
                  - edgeCost(b, d, cartons, n, depot, drop);

        for (int p = i + 1; p < j; p++) {
            int u = tour[p], v = tour[p + 1];
            gain += edgeCost(u, v, cartons, n, depot, drop)
                  - edgeCost(v, u, cartons, n, depot, drop);
        }
        return gain;
    }

    /** Reverse array elements in-place from index {@code lo} to {@code hi} (inclusive). */
    static void reverse(int[] arr, int lo, int hi) {
        while (lo < hi) {
            int tmp = arr[lo]; arr[lo] = arr[hi]; arr[hi] = tmp;
            lo++; hi--;
        }
    }

    private static Pos pickPos(AlgoCarton carton) {
        return GetPickPos.fromCarton(carton);
    }

    // ── Or-opt (segment relocation) ─────────────────────────────

    /**
     * First-improvement or-opt: try relocating segments of 1, 2, or 3
     * carton nodes. Depot copies are never relocated.
     *
     * @return true if an improving move was applied
     */
    static boolean orOptPass(int[] tour, int n,
                             List<AlgoCarton> cartons, Pos depot, Pos drop) {
        int k = Math.max(1, tour.length - n);
        return orOptPass(tour, n, k, new DistanceModel(
                cartons, Collections.nCopies(k, depot), drop, null));
    }

    static boolean orOptPass(int[] tour, int n, int k, DistanceModel distance) {
        int len = tour.length;
        Objective current = objective(tour, n, k, distance);

        for (int segLen = 1; segLen <= Math.min(3, len - 2); segLen++) {
            for (int from = 0; from <= len - segLen; from++) {
                int segEnd = from + segLen - 1;

                if (containsDepot(tour, from, segEnd, n)) continue;

                int prevIdx = (from - 1 + len) % len;

                for (int ins = 0; ins < len; ins++) {
                    if (overlapsWith(ins, from, segEnd, prevIdx, len)) continue;

                    int[] candidate = tour.clone();
                    applyRelocate(candidate, from, segLen, ins);
                    if (hasEmptyRoute(candidate, n)) {
                        continue;
                    }
                    if (objective(candidate, n, k, distance).isBetterThan(current)) {
                        System.arraycopy(candidate, 0, tour, 0, len);
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static boolean containsDepot(int[] tour, int from, int to, int n) {
        for (int p = from; p <= to; p++) {
            if (tour[p] >= n) return true;
        }
        return false;
    }

    private static boolean overlapsWith(int ins, int from, int segEnd,
                                        int prevIdx, int len) {
        if (ins == prevIdx) return true;
        if (from <= segEnd) {
            return ins >= from && ins <= segEnd;
        }
        return ins >= from || ins <= segEnd;
    }

    /**
     * Relocate segment at positions [from … from+segLen−1] to after position
     * {@code insertAfter} in the original array.
     */
    static void applyRelocate(int[] tour, int from, int segLen, int insertAfter) {
        int len = tour.length;
        int[] seg = new int[segLen];
        System.arraycopy(tour, from, seg, 0, segLen);

        List<Integer> rest = new ArrayList<>(len - segLen);
        for (int i = 0; i < len; i++) {
            if (i >= from && i < from + segLen) continue;
            rest.add(tour[i]);
        }

        int adj = insertAfter;
        if (adj >= from + segLen) adj -= segLen;

        for (int s = 0; s < segLen; s++) {
            rest.add(adj + 1 + s, seg[s]);
        }

        for (int i = 0; i < len; i++) tour[i] = rest.get(i);
    }

    // ── Balance (min-max) ───────────────────────────────────────

    /**
     * Relocates cartons from the longest sub-tour to the shortest,
     * accepting a move only when the combined objective improves.
     * Rebuilds the flat tour from sub-tour lists after each move.
     */
    static int[] balance(int[] tour, int n, int k,
                         List<AlgoCarton> cartons, Pos depot, Pos drop) {
        return balance(tour, n, k, new DistanceModel(
                cartons, Collections.nCopies(k, depot), drop, null));
    }

    static int[] balance(int[] tour, int n, int k, DistanceModel distance) {
        if (k <= 1) return tour;
        int[] t = tour.clone();

        for (int iter = 0; iter < MAX_BALANCE_ITER; iter++) {
            List<List<Integer>> subs = splitAtDepotsById(t, n, k);
            if (subs.size() < 2) break;

            long[] costs = new long[subs.size()];
            int maxIdx = 0, minIdx = 0;
            for (int i = 0; i < subs.size(); i++) {
                costs[i] = distance.subTourCost(i, subs.get(i));
                if (costs[i] > costs[maxIdx]) maxIdx = i;
                if (costs[i] < costs[minIdx]) minIdx = i;
            }
            if (maxIdx == minIdx || subs.get(maxIdx).size() <= 1) break;

            Objective curObj = objective(t, n, k, distance);
            Objective bestNewObj = curObj;
            int bestCi = -1, bestInsPos = -1;

            List<Integer> longest = subs.get(maxIdx);
            List<Integer> shortest = subs.get(minIdx);

            for (int ci = 0; ci < longest.size(); ci++) {
                int carton = longest.get(ci);
                List<Integer> reduced = withoutIndex(longest, ci);
                long reducedCost = distance.subTourCost(maxIdx, reduced);

                for (int pos = 0; pos <= shortest.size(); pos++) {
                    List<Integer> expanded = withInsert(shortest, pos, carton);
                    long expandedCost = distance.subTourCost(minIdx, expanded);

                    long newMax = 0, newTotal = 0;
                    for (int s = 0; s < subs.size(); s++) {
                        long c = (s == maxIdx) ? reducedCost
                               : (s == minIdx) ? expandedCost
                               : costs[s];
                        if (c > newMax) newMax = c;
                        newTotal += c;
                    }
                    Objective newObj = new Objective(newMax, newTotal);
                    if (newObj.isBetterThan(bestNewObj)) {
                        bestNewObj = newObj;
                        bestCi = ci;
                        bestInsPos = pos;
                    }
                }
            }

            if (bestCi < 0) break;

            int carton = longest.remove(bestCi);
            shortest.add(bestInsPos, carton);
            t = rebuildTour(subs, n);
        }
        return t;
    }

    private static List<Integer> withoutIndex(List<Integer> list, int idx) {
        List<Integer> copy = new ArrayList<>(list);
        copy.remove(idx);
        return copy;
    }

    private static List<Integer> withInsert(List<Integer> list, int pos, int val) {
        List<Integer> copy = new ArrayList<>(list);
        copy.add(pos, val);
        return copy;
    }

    /** Rebuild flat tour from sub-tours with depot copies in canonical order. */
    static int[] rebuildTour(List<List<Integer>> subs, int n) {
        List<Integer> tour = new ArrayList<>();
        for (int v = 0; v < subs.size(); v++) {
            tour.add(n + v);
            tour.addAll(subs.get(v));
        }
        return tour.stream().mapToInt(Integer::intValue).toArray();
    }

    static int[] repairEmptyRoutes(int[] tour, int n) {
        List<List<Integer>> routes = splitAtDepots(tour, n);
        for (List<Integer> empty : routes) {
            if (!empty.isEmpty()) {
                continue;
            }
            List<Integer> donor = routes.stream()
                    .max(Comparator.comparingInt(List::size))
                    .orElse(null);
            if (donor == null || donor.size() <= 1) {
                break;
            }
            empty.add(donor.remove(donor.size() - 1));
        }
        return rebuildTour(routes, n);
    }

    private static boolean hasEmptyRoute(int[] tour, int n) {
        return hasEmptyRoute(splitAtDepots(tour, n));
    }

    private static boolean hasEmptyRoute(List<List<Integer>> routes) {
        for (List<Integer> route : routes) {
            if (route.isEmpty()) {
                return true;
            }
        }
        return false;
    }

    static final class DistanceModel {
        private final List<AlgoCarton> cartons;
        private final List<Pos> depots;
        private final List<Pos> drops;
        private final List<List<String>> grid;
        private final Map<String, Integer> distanceCache = new HashMap<>();

        DistanceModel(List<AlgoCarton> cartons, List<Pos> depots, Pos drop, List<List<String>> grid) {
            this(cartons, depots, List.of(drop), grid);
        }

        DistanceModel(List<AlgoCarton> cartons, List<Pos> depots, List<Pos> drops, List<List<String>> grid) {
            this.cartons = cartons;
            this.depots = depots;
            this.drops = drops;
            this.grid = grid;
        }

        long subTourCost(int vehicleIndex, List<Integer> route) {
            if (route.isEmpty()) return 0;
            Pos vDrop = drop(vehicleIndex);
            long cost = 0;
            Pos current = depot(vehicleIndex);
            for (int cartonIndex : route) {
                Pos pick = pickPos(cartons.get(cartonIndex));
                cost += distance(current, pick);
                cost += distance(pick, vDrop);
                cost += SERVICE_STEPS_PER_CARTON;
                current = vDrop;
            }
            cost += distance(current, depot(vehicleIndex));
            return cost;
        }

        int initialRank(int cartonIndex) {
            Pos pick = pickPos(cartons.get(cartonIndex));
            int best = Integer.MAX_VALUE;
            for (int i = 0; i < depots.size(); i++) {
                Pos vDrop = drop(i);
                best = Math.min(best, distance(depot(i), pick) + distance(pick, vDrop));
            }
            return best;
        }

        int transitionCost(int from, int to) {
            Pos fromPick = pickPos(cartons.get(from));
            Pos toPick = pickPos(cartons.get(to));
            Pos d = drops.get(0);
            return distance(fromPick, d)
                    + distance(d, toPick)
                    + distance(toPick, d)
                    + SERVICE_STEPS_PER_CARTON;
        }

        private Pos depot(int vehicleIndex) {
            return depots.get(Math.min(vehicleIndex, depots.size() - 1));
        }

        private Pos drop(int vehicleIndex) {
            return drops.get(Math.min(vehicleIndex, drops.size() - 1));
        }

        private int distance(Pos start, Pos goal) {
            String key = start.x() + "," + start.y() + ":" + goal.x() + "," + goal.y();
            return distanceCache.computeIfAbsent(key, ignore -> obstacleAwareDistance(grid, start, goal));
        }
    }

    // ── Double-bridge perturbation ──────────────────────────────

    /**
     * Standard double-bridge: pick 3 random cut points, split the tour
     * into 4 segments A-B-C-D, and reassemble as A-C-B-D.
     */
    static int[] doubleBridge(int[] tour, Random rng) {
        int len = tour.length;
        if (len < 8) return tour.clone();

        TreeSet<Integer> cutSet = new TreeSet<>();
        while (cutSet.size() < 3) {
            cutSet.add(1 + rng.nextInt(len - 1));
        }
        int[] cuts = cutSet.stream().mapToInt(Integer::intValue).toArray();

        List<Integer> result = new ArrayList<>(len);
        for (int i = 0;        i < cuts[0]; i++) result.add(tour[i]);  // A
        for (int i = cuts[1];   i < cuts[2]; i++) result.add(tour[i]); // C
        for (int i = cuts[0];   i < cuts[1]; i++) result.add(tour[i]); // B
        for (int i = cuts[2];   i < len;     i++) result.add(tour[i]); // D

        return result.stream().mapToInt(Integer::intValue).toArray();
    }
}

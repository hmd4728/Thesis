//package com.hmd.warehouseserver.algorithm.method;
//
//import com.hmd.warehouseserver.algorithm.model.AlgoCarton;
//import com.hmd.warehouseserver.algorithm.model.AlgoJob;
//import com.hmd.warehouseserver.algorithm.model.AlgoVehicle;
//import com.hmd.warehouseserver.algorithm.model.Pos;
//import com.hmd.warehouseserver.algorithm.model.Step;
//import com.hmd.warehouseserver.vehicle.entity.Action;
//import org.junit.jupiter.api.Test;
//
//import java.util.List;
//
//import static org.assertj.core.api.Assertions.assertThat;
//
//class Lkh3SolverTest {
//
//    @Test
//    void objectivePrefersLowerMaxRouteCostBeforeLowerTotalCost() {
//        Lkh3Solver.Objective lowerMaxHigherTotal = new Lkh3Solver.Objective(10, 1_000_000);
//        Lkh3Solver.Objective higherMaxLowerTotal = new Lkh3Solver.Objective(11, 1);
//
//        assertThat(lowerMaxHigherTotal.isBetterThan(higherMaxLowerTotal)).isTrue();
//        assertThat(higherMaxLowerTotal.isBetterThan(lowerMaxHigherTotal)).isFalse();
//    }
//
//    @Test
//    void routeCostUsesReachablePickPositionAndSingleCartonDropPattern() {
//        AlgoCarton carton = carton("A", 1, 10, 5);
//        Pos depot = new Pos(0, 0);
//        Pos drop = new Pos(2, 5);
//
//        assertThat(GetPickPos.fromCarton(carton)).isEqualTo(new Pos(9, 5));
//        assertThat(Lkh3Solver.subTourCost(List.of(0), List.of(carton), depot, drop)).isEqualTo(30);
//        assertThat(Lkh3Solver.edgeCost(1, 0, List.of(carton), 1, depot, drop)).isEqualTo(23);
//        assertThat(Lkh3Solver.edgeCost(0, 1, List.of(carton), 1, depot, drop)).isEqualTo(7);
//    }
//
//    @Test
//    void solveKeepsActiveRoutesNonEmptyWhenCartonsCoverVehicles() {
//        List<AlgoCarton> cartons = List.of(
//                carton("A", 1, 2, 0),
//                carton("B", 2, 3, 0),
//                carton("C", 3, 8, 0),
//                carton("D", 4, 9, 0)
//        );
//
//        List<AlgoJob> jobs = Lkh3Solver.solve(cartons, 3, new Pos(0, 0), new Pos(5, 0));
//
//        assertThat(jobs).hasSize(3);
//        assertThat(jobs).allSatisfy(job -> assertThat(job.cartons()).isNotEmpty());
//        assertThat(jobs.stream().mapToInt(job -> job.cartons().size()).sum()).isEqualTo(cartons.size());
//    }
//
//    @Test
//    void solvePadsEmptyJobsWhenVehiclesOutnumberCartons() {
//        List<AlgoJob> jobs = Lkh3Solver.solve(
//                List.of(carton("A", 1, 2, 0)),
//                3,
//                new Pos(0, 0),
//                new Pos(5, 0)
//        );
//
//        assertThat(jobs).hasSize(3);
//        assertThat(jobs.stream().mapToInt(job -> job.cartons().size()).sum()).isEqualTo(1);
//        assertThat(jobs.stream().filter(job -> job.cartons().isEmpty())).hasSize(2);
//    }
//
//    @Test
//    void solveUsesEachVehicleStartForAssignmentCost() {
//        List<AlgoJob> jobs = Lkh3Solver.solve(
//                List.of(
//                        carton("NEAR-A", 1, 2, 0),
//                        carton("NEAR-B", 1, 102, 0)
//                ),
//                List.of(new Pos(0, 0), new Pos(100, 0)),
//                new Pos(50, 0),
//                null
//        );
//
//        assertThat(jobs).hasSize(2);
//        assertThat(jobs.get(0).cartons()).extracting(AlgoCarton::id).containsExactly("NEAR-A");
//        assertThat(jobs.get(1).cartons()).extracting(AlgoCarton::id).containsExactly("NEAR-B");
//    }
//
//    @Test
//    void obstacleAwareDistanceRoutesAroundBlockedCells() {
//        List<List<String>> grid = List.of(
//                List.of(".", ".", "."),
//                List.of(".", "6", "."),
//                List.of(".", ".", ".")
//        );
//
//        assertThat(Lkh3Solver.obstacleAwareDistance(grid, new Pos(0, 1), new Pos(2, 1)))
//                .isEqualTo(4);
//    }
//
//    @Test
//    void mapfRouteBuilderKeepsDepotCartonDropCartonDropDepotShape() {
//        AlgoVehicle vehicle = new AlgoVehicle(
//                "AGV-1",
//                new Pos(0, 0),
//                new Pos(5, 0),
//                new AlgoJob(List.of(
//                        carton("A", 1, 2, 0),
//                        carton("B", 2, 4, 0)
//                )),
//                List.of(),
//                List.of()
//        );
//
//        MapfUtils.RouteResult result = MapfUtils.buildVehicleRoute(vehicle, (start, goal, startTime) ->
//                new MapfUtils.SegmentResult(
//                        List.of(new Step(goal.x(), goal.y(), startTime + 1, Action.MOVE, null)),
//                        1
//                ));
//
//        assertThat(result).isNotNull();
//        assertThat(result.route().stream().map(Step::action))
//                .containsExactly(
//                        Action.MOVE,
//                        Action.PICK,
//                        Action.MOVE,
//                        Action.DROP,
//                        Action.MOVE,
//                        Action.PICK,
//                        Action.MOVE,
//                        Action.DROP,
//                        Action.MOVE
//                );
//        assertThat(result.route().get(result.route().size() - 1))
//                .extracting(Step::x, Step::y)
//                .containsExactly(0, 0);
//    }
//
//    private static AlgoCarton carton(String id, int shelfOrder, int x, int y) {
//        return new AlgoCarton(id, shelfOrder, x, y, 0);
//    }
//}

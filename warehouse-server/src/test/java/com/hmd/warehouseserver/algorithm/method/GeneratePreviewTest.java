//package com.hmd.warehouseserver.algorithm.method;
//
//import com.hmd.warehouseserver.algorithm.model.AlgoCarton;
//import com.hmd.warehouseserver.algorithm.model.AlgoMetrics;
//import com.hmd.warehouseserver.algorithm.model.AlgoVehicle;
//import com.hmd.warehouseserver.algorithm.model.Pos;
//import com.hmd.warehouseserver.algorithm.model.PreviewResult;
//import org.junit.jupiter.api.Test;
//
//import java.util.List;
//
//import static org.assertj.core.api.Assertions.assertThat;
//
//class GeneratePreviewTest {
//
//    @Test
//    void lkhPreviewKeepsOneJobPerVehicleWhenVehiclesOutnumberCartons() {
//        List<AlgoVehicle> vehicles = List.of(
//                vehicle("AGV-1", new Pos(0, 0)),
//                vehicle("AGV-2", new Pos(0, 1)),
//                vehicle("AGV-3", new Pos(0, 2))
//        );
//
//        PreviewResult result = GeneratePreview.run(
//                List.of(new AlgoCarton("C-1", 1, 2, 0, 0)),
//                vehicles,
//                new Pos(5, 0),
//                openGrid(6, 3),
//                1.0
//        );
//
//        assertThat(result.noConflictResult().vehicles()).hasSize(3);
//        assertThat(result.noConflictResult().vehicles())
//                .allSatisfy(vehicle -> assertThat(vehicle.job()).isNotNull());
//        assertThat(result.noConflictResult().vehicles().stream()
//                .mapToInt(vehicle -> vehicle.job().cartons().size()).sum())
//                .isEqualTo(1);
//    }
//
//    @Test
//    void runSafeReturnsEmptyResultWhenPlannerFails() {
//        MapfPlanner failingPlanner = new MapfPlanner() {
//            @Override
//            public String algoKey() {
//                return "broken";
//            }
//
//            @Override
//            public Result solve(List<List<String>> grid, List<AlgoVehicle> vehicles) {
//                throw new IllegalStateException("planner failed");
//            }
//        };
//
//        PreviewResult.AlgoRunResult result = GeneratePreview.runSafe(
//                failingPlanner,
//                openGrid(2, 2),
//                List.of(vehicle("AGV-1", new Pos(0, 0))),
//                1.0
//        );
//
//        assertThat(result.metrics()).isEqualTo(AlgoMetrics.EMPTY);
//        assertThat(result.vehicles()).isEmpty();
//    }
//
//    private static AlgoVehicle vehicle(String code, Pos start) {
//        return new AlgoVehicle(code, start, new Pos(5, 0), null, List.of(), List.of());
//    }
//
//    private static List<List<String>> openGrid(int width, int height) {
//        return java.util.stream.IntStream.range(0, height)
//                .mapToObj(row -> java.util.stream.IntStream.range(0, width)
//                        .mapToObj(col -> ".")
//                        .toList())
//                .toList();
//    }
//}

//package com.hmd.warehouseserver.plan.service;
//
//import com.hmd.warehouseserver.algorithm.model.Pos;
//import com.hmd.warehouseserver.common.entity.XyzCoordinate;
//import com.hmd.warehouseserver.inventory.entity.Carton;
//import com.hmd.warehouseserver.inventory.repository.CartonRepository;
//import com.hmd.warehouseserver.order.entity.Order;
//import com.hmd.warehouseserver.order.entity.OrderLine;
//import com.hmd.warehouseserver.order.repository.OrderRepository;
//import com.hmd.warehouseserver.vehicle.entity.Action;
//import com.hmd.warehouseserver.vehicle.entity.Vehicle;
//import com.hmd.warehouseserver.vehicle.entity.VehicleStatus;
//import com.hmd.warehouseserver.vehicle.repository.JobRepository;
//import com.hmd.warehouseserver.vehicle.repository.VehicleRepository;
//import com.hmd.warehouseserver.warehouse.entity.Layout;
//import com.hmd.warehouseserver.warehouse.entity.XyCoordinate;
//import com.hmd.warehouseserver.warehouse.repository.LayoutRepository;
//import com.hmd.warehouseserver.wave.entity.JobsPreview;
//import com.hmd.warehouseserver.wave.entity.Wave;
//import com.hmd.warehouseserver.wave.entity.WaveStatus;
//import com.hmd.warehouseserver.wave.repository.JobsPreviewRepository;
//import com.hmd.warehouseserver.wave.repository.WaveRepository;
//import com.hmd.warehouseserver.wave.service.WaveService;
//import org.junit.jupiter.api.Test;
//
//import java.util.List;
//import java.util.UUID;
//import java.util.concurrent.atomic.AtomicInteger;
//import java.util.concurrent.atomic.AtomicReference;
//
//import static org.assertj.core.api.Assertions.assertThat;
//import static org.assertj.core.api.Assertions.assertThatThrownBy;
//import static org.mockito.ArgumentMatchers.any;
//import static org.mockito.Mockito.mock;
//import static org.mockito.Mockito.never;
//import static org.mockito.Mockito.verify;
//import static org.mockito.Mockito.when;
//
//class PlanServiceTest {
//
//    private final OrderRepository orderRepository = mock(OrderRepository.class);
//    private final CartonRepository cartonRepository = mock(CartonRepository.class);
//    private final LayoutRepository layoutRepository = mock(LayoutRepository.class);
//    private final VehicleRepository vehicleRepository = mock(VehicleRepository.class);
//    private final JobRepository jobRepository = mock(JobRepository.class);
//    private final JobsPreviewRepository jobsPreviewRepository = mock(JobsPreviewRepository.class);
//    private final WaveRepository waveRepository = mock(WaveRepository.class);
//    private final WaveService waveService = mock(WaveService.class);
//    private final PlanService planService = new PlanService(
//            orderRepository,
//            cartonRepository,
//            layoutRepository,
//            vehicleRepository,
//            jobRepository,
//            jobsPreviewRepository,
//            waveRepository,
//            waveService
//    );
//
//    @Test
//    void calculateCartonsToPickRespectsOrderLineQuantityAndActiveLayout() {
//        UUID layoutId = UUID.randomUUID();
//        Layout layout = Layout.builder().id(layoutId).build();
//        Carton first = carton("SKU-A", 1, 1, 0);
//        Carton second = carton("SKU-A", 1, 2, 0);
//        Carton third = carton("SKU-A", 3, 3, 0);
//        Carton fourth = carton("SKU-A", 4, 4, 0);
//        Order order = order(
//                line("SKU-A", 2),
//                line("SKU-A", 1)
//        );
//
//        when(cartonRepository.findBySkuAndLayoutId("SKU-A", layoutId))
//                .thenReturn(List.of(fourth, third, second, first));
//
//        List<Carton> selected = planService.calculateCartonsToPick(
//                List.of(order),
//                layout,
//                new Pos(0, 0),
//                new Pos(0, 0)
//        );
//
//        assertThat(selected).containsExactly(first, second, third);
//        verify(cartonRepository).findBySkuAndLayoutId("SKU-A", layoutId);
//        verify(cartonRepository, never()).findBySku("SKU-A");
//    }
//
//    @Test
//    void calculateCartonsToPickUsesCartonQuantityAsInventoryUnits() {
//        UUID layoutId = UUID.randomUUID();
//        Layout layout = Layout.builder().id(layoutId).build();
//        Carton stocked = carton("SKU-A", 1, 1, 0);
//        stocked.setQuantity(50);
//        Order order = order(line("SKU-A", 9));
//
//        when(cartonRepository.findBySkuAndLayoutId("SKU-A", layoutId))
//                .thenReturn(List.of(stocked));
//
//        List<Carton> selected = planService.calculateCartonsToPick(
//                List.of(order),
//                layout,
//                new Pos(0, 0),
//                new Pos(0, 0)
//        );
//
//        assertThat(selected).containsExactly(stocked);
//    }
//
//    @Test
//    void calculateCartonsToPickSelectsEnoughCartonRowsForRequiredUnits() {
//        UUID layoutId = UUID.randomUUID();
//        Layout layout = Layout.builder().id(layoutId).build();
//        Carton first = carton("SKU-A", 1, 1, 0);
//        first.setQuantity(7);
//        Carton second = carton("SKU-A", 2, 2, 0);
//        second.setQuantity(5);
//        Carton third = carton("SKU-A", 3, 10, 0);
//        third.setQuantity(20);
//
//        when(cartonRepository.findBySkuAndLayoutId("SKU-A", layoutId))
//                .thenReturn(List.of(third, second, first));
//
//        List<Carton> selected = planService.calculateCartonsToPick(
//                List.of(order(line("SKU-A", 9))),
//                layout,
//                new Pos(0, 0),
//                new Pos(0, 0)
//        );
//
//        assertThat(selected).containsExactly(first, second);
//    }
//
//    @Test
//    void calculateCartonsToPickFiltersUnavailableCartonsBeforeCounting() {
//        UUID layoutId = UUID.randomUUID();
//        Layout layout = Layout.builder().id(layoutId).build();
//        Carton available = carton("SKU-A", 1, 1, 0);
//        Carton empty = carton("SKU-A", 2, 2, 0);
//        empty.setQuantity(0);
//        Carton unlocated = carton("SKU-A", 3, 3, 0);
//        unlocated.setCoordinate(null);
//
//        when(cartonRepository.findBySkuAndLayoutId("SKU-A", layoutId))
//                .thenReturn(List.of(empty, unlocated, available));
//
//        List<Carton> selected = planService.calculateCartonsToPick(
//                List.of(order(line("SKU-A", 1))),
//                layout,
//                new Pos(0, 0),
//                new Pos(0, 0)
//        );
//
//        assertThat(selected).containsExactly(available);
//    }
//
//    @Test
//    void calculateCartonsToPickFailsFastWhenCartonsAreInsufficient() {
//        UUID layoutId = UUID.randomUUID();
//        Layout layout = Layout.builder().id(layoutId).build();
//
//        when(cartonRepository.findBySkuAndLayoutId("SKU-A", layoutId))
//                .thenReturn(List.of(carton("SKU-A", 1, 1, 0)));
//
//        assertThatThrownBy(() -> planService.calculateCartonsToPick(
//                List.of(order(line("SKU-A", 2))),
//                layout,
//                new Pos(0, 0),
//                new Pos(0, 0)
//        ))
//                .isInstanceOf(IllegalArgumentException.class)
//                .hasMessageContaining("Insufficient inventory for SKU SKU-A")
//                .hasMessageContaining("required 2")
//                .hasMessageContaining("available 1");
//    }
//
//    @Test
//    void calculateCartonsToPickKeepsDeterministicSkuOrderForMixedWave() {
//        UUID layoutId = UUID.randomUUID();
//        Layout layout = Layout.builder().id(layoutId).build();
//        Carton skuA = carton("SKU-A", 1, 1, 0);
//        Carton skuB1 = carton("SKU-B", 1, 2, 0);
//        Carton skuB2 = carton("SKU-B", 1, 3, 0);
//
//        when(cartonRepository.findBySkuAndLayoutId("SKU-B", layoutId))
//                .thenReturn(List.of(skuB2, skuB1));
//        when(cartonRepository.findBySkuAndLayoutId("SKU-A", layoutId))
//                .thenReturn(List.of(skuA));
//
//        List<Carton> selected = planService.calculateCartonsToPick(
//                List.of(order(
//                        line("SKU-B", 2),
//                        line("SKU-A", 1)
//                )),
//                layout,
//                new Pos(0, 0),
//                new Pos(0, 0)
//        );
//
//        assertThat(selected).containsExactly(skuB1, skuB2, skuA);
//    }
//
//    @Test
//    void previewPlanSelectsCartonsBuildsPreviewAndMarksWaveReady() {
//        UUID waveId = UUID.randomUUID();
//        UUID layoutId = UUID.randomUUID();
//        Wave wave = Wave.builder().id(waveId).status(WaveStatus.DRAFT).build();
//        Layout layout = Layout.builder()
//                .id(layoutId)
//                .matrix(openGrid(6, 3))
//                .vehicleDropPos(new XyCoordinate(5, 0))
//                .vehicleCellMovingTime(1.0)
//                .build();
//        Order order = order(line("SKU-A", 1));
//        Carton carton = carton("SKU-A", 1, 2, 0);
//        Vehicle vehicle = Vehicle.builder()
//                .id(UUID.randomUUID())
//                .code("AGV-1")
//                .status(VehicleStatus.AVAILABLE)
//                .startPos(new XyCoordinate(0, 0))
//                .build();
//        AtomicInteger savedJobCount = new AtomicInteger();
//        AtomicReference<List<Action>> savedActions = new AtomicReference<>();
//
//        when(waveRepository.findById(waveId)).thenReturn(java.util.Optional.of(wave));
//        when(orderRepository.findByWaveId(waveId)).thenReturn(List.of(order));
//        when(layoutRepository.findByIsActiveTrue()).thenReturn(java.util.Optional.of(layout));
//        when(vehicleRepository.findByStatusOrderByCodeAsc(VehicleStatus.AVAILABLE)).thenReturn(List.of(vehicle));
//        when(jobRepository.findByVehicleIdInAndStatusAndIsActiveTrue(List.of(vehicle.getId()), com.hmd.warehouseserver.vehicle.entity.JobStatus.PROCESSING))
//                .thenReturn(List.of());
//        when(cartonRepository.findBySkuAndLayoutId("SKU-A", layoutId)).thenReturn(List.of(carton));
//        when(jobsPreviewRepository.save(any(JobsPreview.class))).thenAnswer(invocation -> {
//            JobsPreview preview = invocation.getArgument(0);
//            savedJobCount.set(preview.getAlgoDetails().get(0).getJobs().size());
//            savedActions.set(preview.getAlgoDetails().get(0).getJobs().get(0).getSteps().stream()
//                    .map(step -> step.getAction())
//                    .toList());
//            return preview;
//        });
//
//        JobsPreview response = planService.previewPlan(waveId);
//
//        assertThat(wave.getStatus()).isEqualTo(WaveStatus.READY);
//        assertThat(response.getAlgoDetails()).extracting(detail -> detail.getAlgoName())
//                .containsExactly("nc", "cbs", "ca", "eecbs");
//        assertThat(savedJobCount).hasValue(1);
//        assertThat(savedActions.get()).containsSubsequence(Action.PICK, Action.DROP);
//        verify(jobsPreviewRepository).deactivateByWaveId(waveId);
//        verify(waveRepository).save(wave);
//    }
//
//    @Test
//    void previewPlanUsesManualSelectedVehiclesInsteadOfAllAvailableVehicles() {
//        UUID waveId = UUID.randomUUID();
//        UUID layoutId = UUID.randomUUID();
//        Vehicle selected = Vehicle.builder()
//                .id(UUID.randomUUID())
//                .code("AGV-1")
//                .status(VehicleStatus.AVAILABLE)
//                .startPos(new XyCoordinate(0, 0))
//                .build();
//        Wave wave = Wave.builder()
//                .id(waveId)
//                .status(WaveStatus.DRAFT)
//                .selectedVehicles(List.of(selected))
//                .build();
//        Layout layout = Layout.builder()
//                .id(layoutId)
//                .matrix(openGrid(6, 3))
//                .vehicleDropPos(new XyCoordinate(5, 0))
//                .vehicleCellMovingTime(1.0)
//                .build();
//        Order order = order(line("SKU-A", 1));
//        Carton carton = carton("SKU-A", 1, 2, 0);
//        AtomicInteger savedJobCount = new AtomicInteger();
//
//        when(waveRepository.findById(waveId)).thenReturn(java.util.Optional.of(wave));
//        when(orderRepository.findByWaveId(waveId)).thenReturn(List.of(order));
//        when(layoutRepository.findByIsActiveTrue()).thenReturn(java.util.Optional.of(layout));
//        when(jobRepository.findByVehicleIdInAndStatusAndIsActiveTrue(List.of(selected.getId()), com.hmd.warehouseserver.vehicle.entity.JobStatus.PROCESSING))
//                .thenReturn(List.of());
//        when(cartonRepository.findBySkuAndLayoutId("SKU-A", layoutId)).thenReturn(List.of(carton));
//        when(jobsPreviewRepository.save(any(JobsPreview.class))).thenAnswer(invocation -> {
//            JobsPreview preview = invocation.getArgument(0);
//            savedJobCount.set(preview.getAlgoDetails().get(0).getJobs().size());
//            return preview;
//        });
//
//        planService.previewPlan(waveId);
//
//        assertThat(savedJobCount).hasValue(1);
//        verify(vehicleRepository, never()).findByStatusOrderByCodeAsc(VehicleStatus.AVAILABLE);
//    }
//
//    private static Order order(OrderLine... lines) {
//        return Order.builder().orderLines(List.of(lines)).build();
//    }
//
//    private static OrderLine line(String sku, int quantity) {
//        return OrderLine.builder().sku(sku).quantity(quantity).build();
//    }
//
//    private static Carton carton(String sku, int shelfOrder, int x, int y) {
//        return Carton.builder()
//                .id(UUID.randomUUID())
//                .sku(sku)
//                .quantity(1)
//                .shelfOrder(shelfOrder)
//                .cellOrder(1)
//                .cellLevel(1)
//                .coordinate(new XyzCoordinate(x, y, 0))
//                .build();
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

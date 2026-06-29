//package com.hmd.warehouseserver.scheduler.service;
//
//import com.hmd.warehouseserver.order.entity.Order;
//import com.hmd.warehouseserver.order.entity.OrderStatus;
//import com.hmd.warehouseserver.order.repository.OrderRepository;
//import com.hmd.warehouseserver.plan.service.PlanService;
//import com.hmd.warehouseserver.scheduler.dto.SchedulerRunResponse;
//import com.hmd.warehouseserver.scheduler.entity.SchedulerPolicy;
//import com.hmd.warehouseserver.scheduler.repository.SchedulerPolicyRepository;
//import com.hmd.warehouseserver.vehicle.entity.Job;
//import com.hmd.warehouseserver.vehicle.entity.JobStatus;
//import com.hmd.warehouseserver.vehicle.entity.Vehicle;
//import com.hmd.warehouseserver.vehicle.entity.VehicleStatus;
//import com.hmd.warehouseserver.vehicle.repository.JobRepository;
//import com.hmd.warehouseserver.vehicle.repository.VehicleRepository;
//import com.hmd.warehouseserver.warehouse.entity.XyCoordinate;
//import com.hmd.warehouseserver.wave.dto.WaveResponse;
//import com.hmd.warehouseserver.wave.entity.WaveStatus;
//import com.hmd.warehouseserver.wave.service.WaveService;
//import org.junit.jupiter.api.Test;
//import org.mockito.ArgumentCaptor;
//
//import java.time.Instant;
//import java.util.List;
//import java.util.Optional;
//import java.util.UUID;
//
//import static org.assertj.core.api.Assertions.assertThat;
//import static org.mockito.ArgumentMatchers.anyList;
//import static org.mockito.Mockito.mock;
//import static org.mockito.Mockito.never;
//import static org.mockito.Mockito.verify;
//import static org.mockito.Mockito.when;
//
//class SchedulerServiceTest {
//
//    private final SchedulerPolicyRepository policyRepository = mock(SchedulerPolicyRepository.class);
//    private final OrderRepository orderRepository = mock(OrderRepository.class);
//    private final VehicleRepository vehicleRepository = mock(VehicleRepository.class);
//    private final JobRepository jobRepository = mock(JobRepository.class);
//    private final WaveService waveService = mock(WaveService.class);
//    private final PlanService planService = mock(PlanService.class);
//    private final SchedulerService schedulerService = new SchedulerService(
//            policyRepository,
//            orderRepository,
//            vehicleRepository,
//            jobRepository,
//            waveService,
//            planService
//    );
//
//    @Test
//    void schedulingCycleCreatesWaveFromPendingOrdersAndIdleVehicles() {
//        SchedulerPolicy policy = policy(true, 2, 1, false);
//        Order first = order("ORD-1", Instant.parse("2026-05-14T01:00:00Z"));
//        Order second = order("ORD-2", Instant.parse("2026-05-14T02:00:00Z"));
//        Order third = order("ORD-3", Instant.parse("2026-05-14T03:00:00Z"));
//        Vehicle agv1 = vehicle("AGV-1");
//        Vehicle agv2 = vehicle("AGV-2");
//        WaveResponse createdWave = WaveResponse.builder()
//                .id(UUID.randomUUID())
//                .status(WaveStatus.DRAFT.name())
//                .source("AUTO")
//                .build();
//        ArgumentCaptor<List<UUID>> orderIds = ArgumentCaptor.forClass(List.class);
//        ArgumentCaptor<List<UUID>> vehicleIds = ArgumentCaptor.forClass(List.class);
//
//        when(policyRepository.findFirstByOrderByCreatedAtDesc()).thenReturn(Optional.of(policy));
//        when(orderRepository.findByStatus(OrderStatus.PENDING)).thenReturn(List.of(third, first, second));
//        when(vehicleRepository.findByStatusOrderByCodeAsc(VehicleStatus.AVAILABLE)).thenReturn(List.of(agv1, agv2));
//        when(jobRepository.findByVehicleIdInAndStatusAndIsActiveTrue(anyList(), org.mockito.ArgumentMatchers.eq(JobStatus.PROCESSING)))
//                .thenReturn(List.of());
//        when(waveService.createAutomaticWave(orderIds.capture(), vehicleIds.capture())).thenReturn(createdWave);
//
//        SchedulerRunResponse response = schedulerService.runSchedulingCycle();
//
//        assertThat(response.isScheduled()).isTrue();
//        assertThat(orderIds.getValue()).containsExactly(first.getId(), second.getId());
//        assertThat(vehicleIds.getValue()).containsExactly(agv1.getId());
//        verify(planService, never()).previewPlan(createdWave.getId());
//    }
//
//    @Test
//    void schedulingCycleDoesNotDuplicateWhenNoOrdersArePending() {
//        when(policyRepository.findFirstByOrderByCreatedAtDesc())
//                .thenReturn(Optional.of(policy(true, 10, 4, false)));
//        when(orderRepository.findByStatus(OrderStatus.PENDING)).thenReturn(List.of());
//
//        SchedulerRunResponse response = schedulerService.runSchedulingCycle();
//
//        assertThat(response.isScheduled()).isFalse();
//        assertThat(response.getMessage()).isEqualTo("No pending orders");
//        verify(waveService, never()).createAutomaticWave(anyList(), anyList());
//    }
//
//    @Test
//    void schedulingCycleSkipsVehiclesThatAlreadyHaveActiveJobs() {
//        SchedulerPolicy policy = policy(true, 1, 2, false);
//        Order order = order("ORD-1", Instant.parse("2026-05-14T01:00:00Z"));
//        Vehicle busy = vehicle("AGV-1");
//        Vehicle idle = vehicle("AGV-2");
//        Job activeJob = Job.builder()
//                .id(UUID.randomUUID())
//                .vehicle(busy)
//                .status(JobStatus.PROCESSING)
//                .isActive(true)
//                .build();
//        ArgumentCaptor<List<UUID>> vehicleIds = ArgumentCaptor.forClass(List.class);
//
//        when(policyRepository.findFirstByOrderByCreatedAtDesc()).thenReturn(Optional.of(policy));
//        when(orderRepository.findByStatus(OrderStatus.PENDING)).thenReturn(List.of(order));
//        when(vehicleRepository.findByStatusOrderByCodeAsc(VehicleStatus.AVAILABLE)).thenReturn(List.of(busy, idle));
//        when(jobRepository.findByVehicleIdInAndStatusAndIsActiveTrue(anyList(), org.mockito.ArgumentMatchers.eq(JobStatus.PROCESSING)))
//                .thenReturn(List.of(activeJob));
//        when(waveService.createAutomaticWave(anyList(), vehicleIds.capture())).thenReturn(WaveResponse.builder()
//                .id(UUID.randomUUID())
//                .status(WaveStatus.DRAFT.name())
//                .build());
//
//        SchedulerRunResponse response = schedulerService.runSchedulingCycle();
//
//        assertThat(response.isScheduled()).isTrue();
//        assertThat(vehicleIds.getValue()).containsExactly(idle.getId());
//    }
//
//    private static SchedulerPolicy policy(boolean enabled, int maxOrders, int maxVehicles, boolean autoPreview) {
//        return SchedulerPolicy.builder()
//                .id(UUID.randomUUID())
//                .enabled(enabled)
//                .maxOrdersPerWave(maxOrders)
//                .maxVehiclesPerWave(maxVehicles)
//                .autoPreview(autoPreview)
//                .build();
//    }
//
//    private static Order order(String code, Instant arrivalTime) {
//        return Order.builder()
//                .id(UUID.randomUUID())
//                .code(code)
//                .arrivalTime(arrivalTime)
//                .status(OrderStatus.PENDING)
//                .build();
//    }
//
//    private static Vehicle vehicle(String code) {
//        return Vehicle.builder()
//                .id(UUID.randomUUID())
//                .code(code)
//                .status(VehicleStatus.AVAILABLE)
//                .startPos(new XyCoordinate(0, 0))
//                .build();
//    }
//}

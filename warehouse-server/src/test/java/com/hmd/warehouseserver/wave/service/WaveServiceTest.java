//package com.hmd.warehouseserver.wave.service;
//
//import com.hmd.warehouseserver.order.entity.Order;
//import com.hmd.warehouseserver.order.entity.OrderStatus;
//import com.hmd.warehouseserver.order.repository.OrderRepository;
//import com.hmd.warehouseserver.vehicle.entity.JobStatus;
//import com.hmd.warehouseserver.vehicle.entity.Vehicle;
//import com.hmd.warehouseserver.vehicle.entity.VehicleStatus;
//import com.hmd.warehouseserver.vehicle.repository.JobRepository;
//import com.hmd.warehouseserver.vehicle.repository.VehicleRepository;
//import com.hmd.warehouseserver.warehouse.entity.XyCoordinate;
//import com.hmd.warehouseserver.warehouse.repository.LayoutRepository;
//import com.hmd.warehouseserver.wave.dto.ManualOverrideWaveRequest;
//import com.hmd.warehouseserver.wave.dto.WaveResponse;
//import com.hmd.warehouseserver.wave.entity.Wave;
//import com.hmd.warehouseserver.wave.entity.WaveStatus;
//import com.hmd.warehouseserver.wave.repository.JobsPreviewRepository;
//import com.hmd.warehouseserver.wave.repository.WaveRepository;
//import org.junit.jupiter.api.Test;
//
//import java.util.List;
//import java.util.Optional;
//import java.util.UUID;
//
//import static org.assertj.core.api.Assertions.assertThat;
//import static org.assertj.core.api.Assertions.assertThatThrownBy;
//import static org.mockito.ArgumentMatchers.anyList;
//import static org.mockito.Mockito.mock;
//import static org.mockito.Mockito.verify;
//import static org.mockito.Mockito.when;
//
//class WaveServiceTest {
//
//    private final WaveRepository waveRepository = mock(WaveRepository.class);
//    private final OrderRepository orderRepository = mock(OrderRepository.class);
//    private final JobsPreviewRepository jobsPreviewRepository = mock(JobsPreviewRepository.class);
//    private final LayoutRepository layoutRepository = mock(LayoutRepository.class);
//    private final VehicleRepository vehicleRepository = mock(VehicleRepository.class);
//    private final JobRepository jobRepository = mock(JobRepository.class);
//    private final WaveService waveService = new WaveService(
//            waveRepository,
//            orderRepository,
//            jobsPreviewRepository,
//            layoutRepository,
//            vehicleRepository,
//            jobRepository
//    );
//
//    @Test
//    void listWavesMapsSelectedVehiclesFromFetchQuery() {
//        Wave wave = Wave.builder()
//                .id(UUID.randomUUID())
//                .code("WAVE-TEST")
//                .status(WaveStatus.DRAFT)
//                .numberOfOrders(1)
//                .selectedVehicles(List.of(vehicle("AGV-1", VehicleStatus.AVAILABLE)))
//                .build();
//
//        when(waveRepository.findAllWithSelectedVehiclesOrderByCreatedAtDesc()).thenReturn(List.of(wave));
//
//        List<WaveResponse> responses = waveService.listWaves();
//
//        assertThat(responses).hasSize(1);
//        assertThat(responses.getFirst().getSelectedVehicleCodes()).containsExactly("AGV-1");
//    }
//
//    @Test
//    void getWaveUsesFetchQueryForSelectedVehicles() {
//        UUID waveId = UUID.randomUUID();
//        Vehicle selected = vehicle("AGV-2", VehicleStatus.AVAILABLE);
//        Wave wave = Wave.builder()
//                .id(waveId)
//                .code("WAVE-TEST")
//                .status(WaveStatus.DRAFT)
//                .numberOfOrders(1)
//                .selectedVehicles(List.of(selected))
//                .build();
//
//        when(waveRepository.findWithSelectedVehiclesById(waveId)).thenReturn(Optional.of(wave));
//
//        WaveResponse response = waveService.getWave(waveId);
//
//        assertThat(response.getSelectedVehicleIds()).containsExactly(selected.getId());
//        assertThat(response.getSelectedVehicleCodes()).containsExactly("AGV-2");
//    }
//
//    @Test
//    void overrideWaveReplacesOrdersAndSelectedVehiclesWhileDraft() {
//        UUID waveId = UUID.randomUUID();
//        Wave wave = Wave.builder().id(waveId).status(WaveStatus.DRAFT).numberOfOrders(1).build();
//        Order oldOrder = order(OrderStatus.PROCESSING);
//        oldOrder.setWave(wave);
//        Order newOrder = order(OrderStatus.PENDING);
//        Vehicle selected = vehicle("AGV-1", VehicleStatus.AVAILABLE);
//
//        when(waveRepository.findById(waveId)).thenReturn(Optional.of(wave));
//        when(orderRepository.findByWaveId(waveId)).thenReturn(List.of(oldOrder));
//        when(orderRepository.findAllById(List.of(newOrder.getId()))).thenReturn(List.of(newOrder));
//        when(vehicleRepository.findAllById(List.of(selected.getId()))).thenReturn(List.of(selected));
//        when(jobRepository.findByVehicleIdInAndStatusAndIsActiveTrue(List.of(selected.getId()), JobStatus.PROCESSING))
//                .thenReturn(List.of());
//        when(waveRepository.save(wave)).thenReturn(wave);
//
//        WaveResponse response = waveService.overrideWave(waveId, ManualOverrideWaveRequest.builder()
//                .orderIds(List.of(newOrder.getId()))
//                .vehicleIds(List.of(selected.getId()))
//                .build());
//
//        assertThat(oldOrder.getStatus()).isEqualTo(OrderStatus.PENDING);
//        assertThat(oldOrder.getWave()).isNull();
//        assertThat(newOrder.getStatus()).isEqualTo(OrderStatus.PROCESSING);
//        assertThat(newOrder.getWave()).isEqualTo(wave);
//        assertThat(response.getNumberOfOrders()).isEqualTo(1);
//        assertThat(response.getSelectedVehicleIds()).containsExactly(selected.getId());
//        verify(orderRepository).saveAll(anyList());
//    }
//
//    @Test
//    void overrideWaveRejectsReadyWave() {
//        UUID waveId = UUID.randomUUID();
//        Wave wave = Wave.builder().id(waveId).status(WaveStatus.READY).build();
//
//        when(waveRepository.findById(waveId)).thenReturn(Optional.of(wave));
//
//        assertThatThrownBy(() -> waveService.overrideWave(waveId, ManualOverrideWaveRequest.builder()
//                .vehicleIds(List.of(UUID.randomUUID()))
//                .build()))
//                .isInstanceOf(IllegalStateException.class)
//                .hasMessageContaining("DRAFT");
//    }
//
//    private static Order order(OrderStatus status) {
//        return Order.builder()
//                .id(UUID.randomUUID())
//                .code("ORD-" + UUID.randomUUID().toString().substring(0, 6))
//                .status(status)
//                .build();
//    }
//
//    private static Vehicle vehicle(String code, VehicleStatus status) {
//        return Vehicle.builder()
//                .id(UUID.randomUUID())
//                .code(code)
//                .status(status)
//                .startPos(new XyCoordinate(0, 0))
//                .build();
//    }
//}

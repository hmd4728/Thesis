package com.hmd.warehouseserver.scheduler.service;

import com.hmd.warehouseserver.order.entity.Order;
import com.hmd.warehouseserver.order.entity.OrderStatus;
import com.hmd.warehouseserver.order.repository.OrderRepository;
import com.hmd.warehouseserver.plan.service.PlanService;
import com.hmd.warehouseserver.scheduler.dto.SchedulerPolicyRequest;
import com.hmd.warehouseserver.scheduler.dto.SchedulerPolicyResponse;
import com.hmd.warehouseserver.scheduler.dto.SchedulerRunResponse;
import com.hmd.warehouseserver.scheduler.entity.SchedulerPolicy;
import com.hmd.warehouseserver.scheduler.repository.SchedulerPolicyRepository;
import com.hmd.warehouseserver.vehicle.entity.JobStatus;
import com.hmd.warehouseserver.vehicle.entity.Vehicle;
import com.hmd.warehouseserver.vehicle.entity.VehicleStatus;
import com.hmd.warehouseserver.vehicle.repository.JobRepository;
import com.hmd.warehouseserver.vehicle.repository.VehicleRepository;
import com.hmd.warehouseserver.wave.dto.WaveResponse;
import com.hmd.warehouseserver.wave.service.WaveService;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class SchedulerService {

    private static final int DEFAULT_MAX_ORDERS = 10;
    private static final int DEFAULT_MAX_VEHICLES = 4;

    private final SchedulerPolicyRepository policyRepository;
    private final OrderRepository orderRepository;
    private final VehicleRepository vehicleRepository;
    private final JobRepository jobRepository;
    private final WaveService waveService;
    private final PlanService planService;

    @Transactional(readOnly = true)
    public SchedulerPolicyResponse getPolicy() {
        return toPolicyResponse(currentPolicy());
    }

    @Transactional
    public SchedulerPolicyResponse savePolicy(SchedulerPolicyRequest request) {
        SchedulerPolicy policy = currentPolicy();
        if (request.getEnabled() != null) {
            policy.setEnabled(request.getEnabled());
        }
        if (request.getMaxOrdersPerWave() != null) {
            policy.setMaxOrdersPerWave(request.getMaxOrdersPerWave());
        }
        if (request.getMaxVehiclesPerWave() != null) {
            policy.setMaxVehiclesPerWave(request.getMaxVehiclesPerWave());
        }
        if (request.getAutoPreview() != null) {
            policy.setAutoPreview(request.getAutoPreview());
        }
        return toPolicyResponse(policyRepository.save(policy));
    }

    @Scheduled(fixedDelayString = "${app.scheduler.poll-delay-ms:5000}")
    @Transactional
    public void poll() {
        runSchedulingCycle();
    }

    @Transactional
    public SchedulerRunResponse runSchedulingCycle() {
        SchedulerPolicy policy = currentPolicy();
        if (!policy.isEnabled()) {
            return SchedulerRunResponse.builder()
                    .scheduled(false)
                    .message("Scheduler policy is disabled")
                    .build();
        }

        List<Order> allPendingOrders = orderRepository.findByStatus(OrderStatus.PENDING).stream()
                .sorted(Comparator
                        .comparing(Order::getArrivalTime, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(Order::getCode, Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();
        Order firstScopedOrder = allPendingOrders.stream()
                .filter(order -> order.getLayout() != null)
                .findFirst()
                .orElse(null);
        List<Order> pendingOrders = firstScopedOrder == null
                ? List.of()
                : allPendingOrders.stream()
                        .filter(order -> order.getLayout() != null
                                && firstScopedOrder.getLayout().getId().equals(order.getLayout().getId()))
                        .limit(policy.getMaxOrdersPerWave())
                        .toList();
        if (pendingOrders.isEmpty()) {
            return SchedulerRunResponse.builder()
                    .scheduled(false)
                    .message("No pending orders with a layout")
                    .build();
        }

        UUID layoutId = firstScopedOrder.getLayout().getId();
        List<Vehicle> vehicles = availableIdleVehicles(policy.getMaxVehiclesPerWave(), layoutId);
        if (vehicles.isEmpty()) {
            return SchedulerRunResponse.builder()
                    .scheduled(false)
                    .message("No available idle vehicles")
                    .build();
        }

        WaveResponse wave = waveService.createAutomaticWave(
                pendingOrders.stream().map(Order::getId).toList(),
                vehicles.stream().map(Vehicle::getId).toList()
        );

        if (policy.isAutoPreview()) {
            try {
                planService.previewPlan(wave.getId());
                wave = waveService.getWave(wave.getId());
            } catch (RuntimeException ex) {
                waveService.markFailed(wave.getId());
                throw ex;
            }
        }

        return SchedulerRunResponse.builder()
                .scheduled(true)
                .message(policy.isAutoPreview() ? "Wave scheduled and previewed" : "Wave scheduled")
                .wave(wave)
                .build();
    }

    private List<Vehicle> availableIdleVehicles(int maxVehicles, UUID layoutId) {
        List<Vehicle> available = vehicleRepository.findByLayoutIdAndStatusOrderByCodeAsc(layoutId, VehicleStatus.AVAILABLE);
        if (available.isEmpty()) {
            return List.of();
        }

        List<UUID> candidateIds = available.stream().map(Vehicle::getId).toList();
        Set<UUID> busyVehicleIds = jobRepository
                .findByVehicleIdInAndStatusAndIsActiveTrue(candidateIds, JobStatus.PROCESSING)
                .stream()
                .map(job -> job.getVehicle().getId())
                .collect(java.util.stream.Collectors.toSet());

        return available.stream()
                .filter(vehicle -> !busyVehicleIds.contains(vehicle.getId()))
                .limit(maxVehicles)
                .toList();
    }

    private SchedulerPolicy currentPolicy() {
        return policyRepository.findFirstByOrderByCreatedAtDesc()
                .orElseGet(() -> SchedulerPolicy.builder()
                        .enabled(false)
                        .maxOrdersPerWave(DEFAULT_MAX_ORDERS)
                        .maxVehiclesPerWave(DEFAULT_MAX_VEHICLES)
                        .autoPreview(true)
                        .build());
    }

    private SchedulerPolicyResponse toPolicyResponse(SchedulerPolicy policy) {
        return SchedulerPolicyResponse.builder()
                .id(policy.getId())
                .enabled(policy.isEnabled())
                .maxOrdersPerWave(policy.getMaxOrdersPerWave())
                .maxVehiclesPerWave(policy.getMaxVehiclesPerWave())
                .autoPreview(policy.isAutoPreview())
                .createdAt(policy.getCreatedAt())
                .updatedAt(policy.getUpdatedAt())
                .build();
    }
}

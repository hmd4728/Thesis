package com.hmd.warehouseserver.wave.service;

import com.hmd.warehouseserver.order.entity.Order;
import com.hmd.warehouseserver.order.entity.OrderStatus;
import com.hmd.warehouseserver.order.repository.OrderRepository;
import com.hmd.warehouseserver.vehicle.entity.JobStatus;
import com.hmd.warehouseserver.vehicle.entity.Vehicle;
import com.hmd.warehouseserver.vehicle.entity.VehicleStatus;
import com.hmd.warehouseserver.vehicle.repository.JobRepository;
import com.hmd.warehouseserver.vehicle.repository.VehicleRepository;
import com.hmd.warehouseserver.wave.dto.CreateWaveRequest;
import com.hmd.warehouseserver.wave.dto.ManualOverrideWaveRequest;
import com.hmd.warehouseserver.wave.dto.WaveResponse;
import com.hmd.warehouseserver.wave.entity.Wave;
import com.hmd.warehouseserver.warehouse.entity.Layout;
import com.hmd.warehouseserver.wave.entity.WaveSource;
import com.hmd.warehouseserver.wave.entity.WaveStatus;
import com.hmd.warehouseserver.wave.repository.JobsPreviewRepository;
import com.hmd.warehouseserver.wave.repository.WaveRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class WaveService {

    private final WaveRepository waveRepository;
    private final OrderRepository orderRepository;
    private final JobsPreviewRepository jobsPreviewRepository;
    private final VehicleRepository vehicleRepository;
    private final JobRepository jobRepository;

    @Transactional(readOnly = true)
    public List<WaveResponse> listWaves() {
        return waveRepository.findAllWithSelectedVehiclesOrderByCreatedAtDesc()
                .stream()
                .map(this::toWaveResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public WaveResponse getWave(UUID id) {
        Wave wave = waveRepository.findWithSelectedVehiclesById(id)
                .orElseThrow(() -> new IllegalArgumentException("Wave not found: " + id));
        return toWaveResponse(wave);
    }

    @Transactional
    public WaveResponse createWave(CreateWaveRequest request) {
        return createWave(request.getOrderIds(), request.getVehicleIds(), WaveSource.MANUAL);
    }

    @Transactional
    public WaveResponse createAutomaticWave(List<UUID> orderIds, List<UUID> vehicleIds) {
        return createWave(orderIds, vehicleIds, WaveSource.AUTO);
    }

    private WaveResponse createWave(List<UUID> orderIds, List<UUID> vehicleIds, WaveSource source) {
        List<UUID> distinctOrderIds = distinctIds(orderIds, "orderIds");
        if (distinctOrderIds.isEmpty()) {
            throw new IllegalArgumentException("orderIds cannot be empty");
        }
        List<Order> orders = orderRepository.findAllById(distinctOrderIds);
        if (orders.size() != distinctOrderIds.size()) {
            throw new IllegalArgumentException(
                    "Some orders were not found. Requested " + distinctOrderIds.size()
                            + ", found " + orders.size());
        }
        List<Order> nonPending = orders.stream()
                .filter(o -> o.getStatus() != OrderStatus.PENDING)
                .toList();
        if (!nonPending.isEmpty()) {
            throw new IllegalArgumentException(
                    "All orders must be PENDING. Non-pending order IDs: "
                            + nonPending.stream().map(o -> o.getId().toString()).toList());
        }
        Layout layout = requireSingleOrderLayout(orders);
        List<Vehicle> selectedVehicles = resolveAvailableVehicles(vehicleIds, layout);

        String code = "WAVE-" + UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase();
        Wave wave = Wave.builder()
                .code(code)
                .status(WaveStatus.DRAFT)
                .numberOfOrders(distinctOrderIds.size())
                .source(source)
                .selectedVehicles(selectedVehicles)
                .layout(layout)
                .build();
        wave = waveRepository.save(wave);

        for (Order order : orders) {
            order.setWave(wave);
            order.setStatus(OrderStatus.PROCESSING);
        }
        orderRepository.saveAll(orders);

        return toWaveResponse(wave);
    }

    @Transactional
    public WaveResponse overrideWave(UUID id, ManualOverrideWaveRequest request) {
        Wave wave = waveRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Wave not found: " + id));
        if (wave.getStatus() != WaveStatus.DRAFT) {
            throw new IllegalStateException(
                    "Manual override is only allowed for DRAFT waves. Current status: " + wave.getStatus());
        }
        if (request.getOrderIds() == null && request.getVehicleIds() == null) {
            throw new IllegalArgumentException("At least one of orderIds or vehicleIds must be provided");
        }

        if (request.getOrderIds() != null) {
            Layout layout = replaceWaveOrders(wave, request.getOrderIds());
            wave.setLayout(layout);
            validateSelectedVehicleLayout(wave.getSelectedVehicles(), layout);
        }
        if (request.getVehicleIds() != null) {
            if (wave.getLayout() == null) {
                throw new IllegalArgumentException("Wave has no layout; select orders first.");
            }
            wave.setSelectedVehicles(resolveAvailableVehicles(request.getVehicleIds(), wave.getLayout()));
        }
        wave.setSource(WaveSource.MANUAL);

        return toWaveResponse(waveRepository.save(wave));
    }

    @Transactional
    public void cancelWave(UUID id) {
        Wave wave = waveRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Wave not found: " + id));

        if (wave.getStatus() != WaveStatus.DRAFT
                && wave.getStatus() != WaveStatus.READY
                && wave.getStatus() != WaveStatus.FAILED) {
            throw new IllegalStateException(
                    "Wave can only be cancelled from DRAFT, READY, or FAILED status. Current status: "
                            + wave.getStatus());
        }

        wave.setStatus(WaveStatus.FAILED);
        waveRepository.save(wave);

        List<Order> orders = orderRepository.findByWaveId(id);
        for (Order order : orders) {
            order.setStatus(OrderStatus.PENDING);
            order.setWave(null);
        }
        orderRepository.saveAll(orders);

        List<com.hmd.warehouseserver.wave.entity.JobsPreview> previews = jobsPreviewRepository.findByWaveId(id);
        if (!previews.isEmpty()) {
            jobsPreviewRepository.deleteAll(previews);
        }
    }

    @Transactional
    public void markFailed(UUID id) {
        Wave wave = waveRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Wave not found: " + id));
        wave.setStatus(WaveStatus.FAILED);
        waveRepository.save(wave);
    }

    @Transactional
    public void finishWave(UUID waveId) {
        waveRepository.updateStatusById(waveId, WaveStatus.FULFILLED);
    }

    @Transactional
    public void updateWaveMetrics(UUID id, double pickTime, double avgCompletion, double stoppingTime) {
        Wave wave = waveRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Wave not found: " + id));
        wave.setEstimatedPickingTime(pickTime);
        wave.setAvgOrderCompletionTime(avgCompletion);
        wave.setEstimatedVehiclesStoppingTime(stoppingTime);
        waveRepository.save(wave);
    }

    private WaveResponse toWaveResponse(Wave wave) {
        List<Vehicle> selectedVehicles = wave.getSelectedVehicles() == null
                ? List.of()
                : wave.getSelectedVehicles();
        return WaveResponse.builder()
                .id(wave.getId())
                .code(wave.getCode())
                .status(wave.getStatus() != null ? wave.getStatus().name() : null)
                .source(wave.getSource() != null ? wave.getSource().name() : null)
                .numberOfOrders(wave.getNumberOfOrders())
                .selectedVehicleIds(selectedVehicles.stream().map(Vehicle::getId).toList())
                .selectedVehicleCodes(selectedVehicles.stream().map(Vehicle::getCode).toList())
                .layoutId(wave.getLayout() != null ? wave.getLayout().getId() : null)
                .estimatedPickingTime(wave.getEstimatedPickingTime())
                .avgOrderCompletionTime(wave.getAvgOrderCompletionTime())
                .estimatedVehiclesStoppingTime(wave.getEstimatedVehiclesStoppingTime())
                .createdAt(wave.getCreatedAt())
                .updatedAt(wave.getUpdatedAt())
                .createdBy(wave.getCreatedBy())
                .updatedBy(wave.getUpdatedBy())
                .build();
    }

    private Layout replaceWaveOrders(Wave wave, List<UUID> requestedOrderIds) {
        List<UUID> orderIds = distinctIds(requestedOrderIds, "orderIds");
        if (orderIds.isEmpty()) {
            throw new IllegalArgumentException("orderIds cannot be empty");
        }

        List<Order> currentOrders = orderRepository.findByWaveId(wave.getId());
        List<Order> requestedOrders = orderRepository.findAllById(orderIds);
        if (requestedOrders.size() != orderIds.size()) {
            throw new IllegalArgumentException(
                    "Some orders were not found. Requested " + orderIds.size()
                            + ", found " + requestedOrders.size());
        }
        Layout layout = requireSingleOrderLayout(requestedOrders);

        List<UUID> requestedSet = new ArrayList<>(orderIds);
        for (Order order : currentOrders) {
            if (!requestedSet.contains(order.getId())) {
                order.setStatus(OrderStatus.PENDING);
                order.setWave(null);
            }
        }

        for (Order order : requestedOrders) {
            boolean alreadyInWave = order.getWave() != null && wave.getId().equals(order.getWave().getId());
            if (order.getStatus() != OrderStatus.PENDING && !alreadyInWave) {
                throw new IllegalArgumentException(
                        "All replacement orders must be PENDING or already belong to this wave. Order "
                                + order.getId() + " is " + order.getStatus());
            }
            order.setWave(wave);
            order.setStatus(OrderStatus.PROCESSING);
        }

        List<Order> toSave = new ArrayList<>(currentOrders);
        for (Order order : requestedOrders) {
            if (!toSave.contains(order)) {
                toSave.add(order);
            }
        }
        orderRepository.saveAll(toSave);
        wave.setNumberOfOrders(orderIds.size());
        return layout;
    }

    private List<Vehicle> resolveAvailableVehicles(List<UUID> vehicleIds, Layout layout) {
        if (vehicleIds == null || vehicleIds.isEmpty()) {
            return List.of();
        }

        List<UUID> ids = distinctIds(vehicleIds, "vehicleIds");
        List<Vehicle> vehicles = vehicleRepository.findAllById(ids);
        if (vehicles.size() != ids.size()) {
            throw new IllegalArgumentException(
                    "Some vehicles were not found. Requested " + ids.size() + ", found " + vehicles.size());
        }
        validateSelectedVehicleLayout(vehicles, layout);

        List<Vehicle> unavailable = vehicles.stream()
                .filter(v -> v.getStatus() != VehicleStatus.AVAILABLE)
                .toList();
        if (!unavailable.isEmpty()) {
            throw new IllegalArgumentException(
                    "Selected vehicles must be AVAILABLE. Unavailable vehicle codes: "
                            + unavailable.stream().map(Vehicle::getCode).toList());
        }

        List<com.hmd.warehouseserver.vehicle.entity.Job> activeJobs =
                jobRepository.findByVehicleIdInAndStatusAndIsActiveTrue(ids, JobStatus.PROCESSING);
        if (!activeJobs.isEmpty()) {
            throw new IllegalArgumentException(
                    "Selected vehicles already have active jobs: "
                            + activeJobs.stream().map(j -> j.getVehicle().getCode()).toList());
        }

        return ids.stream()
                .map(id -> vehicles.stream()
                        .filter(v -> id.equals(v.getId()))
                        .findFirst()
                        .orElseThrow())
                .collect(java.util.stream.Collectors.toCollection(ArrayList::new));
    }

    private Layout requireSingleOrderLayout(List<Order> orders) {
        if (orders == null || orders.isEmpty()) {
            throw new IllegalArgumentException("Orders cannot be empty");
        }
        Layout layout = null;
        for (Order order : orders) {
            if (order.getLayout() == null) {
                throw new IllegalArgumentException("Order has no layout: " + order.getId());
            }
            if (layout == null) {
                layout = order.getLayout();
            } else if (!layout.getId().equals(order.getLayout().getId())) {
                throw new IllegalArgumentException("All orders in a wave must belong to the same layout");
            }
        }
        return layout;
    }

    private void validateSelectedVehicleLayout(List<Vehicle> vehicles, Layout layout) {
        if (vehicles == null || vehicles.isEmpty()) {
            return;
        }
        if (layout == null) {
            throw new IllegalArgumentException("Wave layout is required before selecting vehicles");
        }
        List<Vehicle> wrongLayout = vehicles.stream()
                .filter(v -> v.getLayout() == null || !layout.getId().equals(v.getLayout().getId()))
                .toList();
        if (!wrongLayout.isEmpty()) {
            throw new IllegalArgumentException(
                    "Selected vehicles must belong to layout " + layout.getId()
                            + ". Wrong-layout vehicle codes: "
                            + wrongLayout.stream().map(Vehicle::getCode).toList());
        }
    }

    private List<UUID> distinctIds(List<UUID> ids, String fieldName) {
        if (ids == null) {
            return List.of();
        }
        if (ids.stream().anyMatch(java.util.Objects::isNull)) {
            throw new IllegalArgumentException(fieldName + " cannot contain null values");
        }
        return new ArrayList<>(new LinkedHashSet<>(ids));
    }
}

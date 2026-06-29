package com.hmd.warehouseserver.plan.service;

import com.hmd.warehouseserver.algorithm.method.GeneratePreview;
import com.hmd.warehouseserver.algorithm.model.AlgoCarton;
import com.hmd.warehouseserver.algorithm.model.AlgoMetrics;
import com.hmd.warehouseserver.algorithm.model.AlgoVehicle;
import com.hmd.warehouseserver.algorithm.model.Pos;
import com.hmd.warehouseserver.algorithm.model.PreviewResult;
import com.hmd.warehouseserver.inventory.entity.Carton;
import com.hmd.warehouseserver.inventory.repository.CartonRepository;
import com.hmd.warehouseserver.order.entity.Order;
import com.hmd.warehouseserver.order.entity.OrderLine;
import com.hmd.warehouseserver.order.repository.OrderRepository;
import com.hmd.warehouseserver.vehicle.entity.Job;
import com.hmd.warehouseserver.vehicle.entity.JobStatus;
import com.hmd.warehouseserver.vehicle.entity.Vehicle;
import com.hmd.warehouseserver.vehicle.entity.VehicleStatus;
import com.hmd.warehouseserver.vehicle.entity.jobdata.JobCartonRef;
import com.hmd.warehouseserver.vehicle.entity.jobdata.JobConflictData;
import com.hmd.warehouseserver.vehicle.entity.jobdata.JobCoordinate2D;
import com.hmd.warehouseserver.vehicle.entity.jobdata.JobStepData;
import com.hmd.warehouseserver.vehicle.repository.JobRepository;
import com.hmd.warehouseserver.vehicle.repository.VehicleRepository;
import com.hmd.warehouseserver.warehouse.entity.Layout;
import com.hmd.warehouseserver.wave.entity.JobsPreview;
import com.hmd.warehouseserver.wave.entity.Wave;
import com.hmd.warehouseserver.wave.entity.WaveStatus;
import com.hmd.warehouseserver.wave.entity.preview.AlgoDetail;
import com.hmd.warehouseserver.wave.entity.preview.PreviewCarton;
import com.hmd.warehouseserver.wave.entity.preview.PreviewConflict;
import com.hmd.warehouseserver.wave.entity.preview.PreviewCoordinate2D;
import com.hmd.warehouseserver.wave.entity.preview.PreviewCoordinate3D;
import com.hmd.warehouseserver.wave.entity.preview.PreviewJob;
import com.hmd.warehouseserver.wave.entity.preview.PreviewStep;
import com.hmd.warehouseserver.wave.entity.preview.WithoutCollisionHandlingData;
import com.hmd.warehouseserver.wave.repository.JobsPreviewRepository;
import com.hmd.warehouseserver.wave.repository.WaveRepository;
import com.hmd.warehouseserver.wave.service.WaveService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PlanService {

    private final OrderRepository orderRepository;
    private final CartonRepository cartonRepository;
    private final VehicleRepository vehicleRepository;
    private final JobRepository jobRepository;
    private final JobsPreviewRepository jobsPreviewRepository;
    private final WaveRepository waveRepository;
    private final WaveService waveService;

    @Transactional
    public JobsPreview previewPlan(UUID waveId) {
        Wave wave = waveRepository.findById(waveId)
                .orElseThrow(() -> new IllegalArgumentException("Wave not found: " + waveId));

        if (wave.getStatus() != WaveStatus.DRAFT) {
            throw new IllegalStateException(
                    "Preview can only be generated for DRAFT waves. Current status: " + wave.getStatus());
        }

        List<Order> orders = orderRepository.findByWaveId(waveId);
        if (orders.isEmpty()) {
            throw new IllegalArgumentException("No orders associated with wave: " + waveId);
        }

        Layout layout = wave.getLayout();
        if (layout == null) {
            throw new IllegalArgumentException("Wave has no layout: " + waveId);
        }
        if (layout.getMatrix() == null || layout.getMatrix().isEmpty()) {
            throw new IllegalArgumentException("Wave layout matrix is empty: " + layout.getId());
        }
        if (layout.getVehicleDropPos() == null) {
            throw new IllegalArgumentException("Wave layout has no vehicle drop position: " + layout.getId());
        }

        List<Vehicle> vehicles = vehiclesForPlanning(wave, layout);
        if (vehicles.isEmpty()) {
            throw new IllegalArgumentException("No available vehicles found for wave planning");
        }
        if (vehicles.stream().anyMatch(v -> v.getStartPos() == null)) {
            throw new IllegalArgumentException("One or more vehicles has no start position");
        }

        Pos defaultDropPos = new Pos(layout.getVehicleDropPos().getX(), layout.getVehicleDropPos().getY());
        List<Pos> dropZoneCells = collectDropZoneCells(layout.getMatrix());
        if (dropZoneCells.isEmpty()) {
            dropZoneCells = List.of(defaultDropPos);
        }
        Pos cartonSelectionOrigin = new Pos(
                vehicles.getFirst().getStartPos().getX(),
                vehicles.getFirst().getStartPos().getY());

        List<Carton> cartonsToPick = calculateCartonsToPick(orders, layout, cartonSelectionOrigin, defaultDropPos);
        if (cartonsToPick.isEmpty()) {
            throw new IllegalArgumentException("No cartons can be selected from the wave's orders");
        }

        List<AlgoCarton> algoCartons = cartonsToPick.stream().map(this::toAlgoCarton).toList();
        List<Pos> finalDropZoneCells = dropZoneCells;
        List<AlgoVehicle> algoVehicles = new ArrayList<>();
        for (int i = 0; i < vehicles.size(); i++) {
            Vehicle v = vehicles.get(i);
            Pos vehicleDrop = finalDropZoneCells.get(i % finalDropZoneCells.size());
            algoVehicles.add(new AlgoVehicle(
                    v.getCode(),
                    new Pos(v.getStartPos().getX(), v.getStartPos().getY()),
                    vehicleDrop,
                    null,
                    List.of(),
                    List.of()));
        }

        PreviewResult result = GeneratePreview.run(
                algoCartons,
                algoVehicles,
                defaultDropPos,
                layout.getMatrix(),
                layout.getVehicleCellMovingTime()
        );

        AlgoMetrics selectedMetrics = selectSummaryMetrics(result);
        wave.setStatus(WaveStatus.READY);
        wave.setEstimatedPickingTime(selectedMetrics.estimatedPickingTime());
        wave.setAvgOrderCompletionTime(selectedMetrics.estimatedPickingTime() / Math.max(1, orders.size()));
        wave.setEstimatedVehiclesStoppingTime(selectedMetrics.estimatedVehiclesStoppingTime());
        waveRepository.save(wave);

        JobsPreview previewToSave = JobsPreview.builder()
                .wave(wave)
                .withoutCollisionHandlingData(
                        WithoutCollisionHandlingData.builder()
                                .estimatedPickingTime(result.noConflictResult().metrics().estimatedPickingTime())
                                .totalPathLength(result.noConflictResult().metrics().totalPathLength())
                                .averagePathLength(result.noConflictResult().metrics().averagePathLength())
                                .build()
                )
                .algoDetails(List.of(
                        toAlgoDetail("nc", result.noConflictResult().metrics(), result.noConflictResult().vehicles()),
                        toAlgoDetail("cbs", result.cbsResult().metrics(), result.cbsResult().vehicles()),
                        toAlgoDetail("ca", result.cooperativeAStarResult().metrics(), result.cooperativeAStarResult().vehicles()),
                        toAlgoDetail("eecbs", result.eecbsResult().metrics(), result.eecbsResult().vehicles())
                ))
                .active(true)
                .build();

        jobsPreviewRepository.deactivateByWaveId(waveId);
        JobsPreview saved = jobsPreviewRepository.save(previewToSave);

        // Strip job detail from response to keep payload lightweight
        return toLightweightPreview(saved);
    }

    private AlgoMetrics selectSummaryMetrics(PreviewResult result) {
        return List.of(
                        result.cooperativeAStarResult().metrics(),
                        result.cbsResult().metrics(),
                        result.eecbsResult().metrics()
                )
                .stream()
                .min(this::comparePlanMetrics)
                .orElse(result.cooperativeAStarResult().metrics());
    }

    private int comparePlanMetrics(AlgoMetrics left, AlgoMetrics right) {
        int byTime = Double.compare(left.estimatedPickingTime(), right.estimatedPickingTime());
        if (byTime != 0) {
            return byTime;
        }
        int byIdle = Integer.compare(left.idleSteps(), right.idleSteps());
        if (byIdle != 0) {
            return byIdle;
        }
        int byPath = Double.compare(left.totalPathLength(), right.totalPathLength());
        if (byPath != 0) {
            return byPath;
        }
        return Integer.compare(left.totalConstraintsAdded(), right.totalConstraintsAdded());
    }

    @Transactional
    public Map<String, Object> startPicking(UUID waveId, String algo) {
        Wave wave = waveRepository.findById(waveId)
                .orElseThrow(() -> new IllegalArgumentException("Wave not found: " + waveId));

        if (wave.getStatus() != WaveStatus.READY) {
            throw new IllegalStateException(
                    "Picking can only start for READY waves. Current status: " + wave.getStatus());
        }
        if (wave.getLayout() == null) {
            throw new IllegalArgumentException("Wave has no layout: " + waveId);
        }

        JobsPreview preview = jobsPreviewRepository.findByWaveId(waveId)
                .stream()
                .filter(JobsPreview::isActive)
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException(
                        "No active preview found for wave: " + waveId + ". Run preview-plan first."));

        String normalizedAlgo = algo == null ? "" : algo.trim().toLowerCase(Locale.ROOT);
        AlgoDetail selected = preview.getAlgoDetails() == null
                ? null
                : preview.getAlgoDetails().stream()
                        .filter(d -> d.getAlgoName() != null && d.getAlgoName().equalsIgnoreCase(normalizedAlgo))
                        .findFirst()
                        .orElse(null);

        if (selected == null) {
            throw new IllegalArgumentException("Algorithm not found in active preview: " + algo);
        }
        if (selected.getJobs() == null || selected.getJobs().isEmpty()) {
            throw new IllegalStateException("Selected algorithm has no jobs to start.");
        }

        List<Job> jobs = selected.getJobs().stream()
                .map(previewJob -> {
                    Vehicle vehicle = vehicleRepository.findByLayoutIdAndCode(
                                    wave.getLayout().getId(), previewJob.getVehicleCode())
                            .orElseThrow(() -> new IllegalArgumentException(
                                    "Vehicle not found for layout/code: "
                                            + wave.getLayout().getId() + "/" + previewJob.getVehicleCode()));
                    return Job.builder()
                            .wave(wave)
                            .vehicle(vehicle)
                            .status(JobStatus.PROCESSING)
                            .algo(normalizedAlgo)
                            .cartons(previewJob.getCartons() == null ? List.of() : previewJob.getCartons().stream()
                                    .map(c -> JobCartonRef.builder().id(c.getId()).isPicked(false).build())
                                    .toList())
                            .steps(previewJob.getSteps() == null ? List.of() : previewJob.getSteps().stream()
                                    .map(s -> JobStepData.builder()
                                            .coordinate(s.getCoordinate() == null ? null : JobCoordinate2D.builder()
                                                    .x(s.getCoordinate().getX())
                                                    .y(s.getCoordinate().getY())
                                                    .build())
                                            .action(s.getAction())
                                            .pickPos(s.getPickPos() == null ? null : JobCoordinate2D.builder()
                                                    .x(s.getPickPos().getX())
                                                    .y(s.getPickPos().getY())
                                                    .build())
                                            .build())
                                    .toList())
                            .conflicts(previewJob.getConflicts() == null ? List.of() : previewJob.getConflicts().stream()
                                    .map(group -> group.stream()
                                            .map(c -> JobConflictData.builder()
                                                    .coordinate(c.getCoordinate() == null ? null : JobCoordinate2D.builder()
                                                            .x(c.getCoordinate().getX())
                                                            .y(c.getCoordinate().getY())
                                                            .build())
                                                    .resolution(c.getResolution())
                                                    .t(c.getT())
                                                    .conflictType(c.getConflictType())
                                                    .vehicleCode(c.getVehicleCode())
                                                    .build())
                                            .toList())
                                    .toList())
                            .isActive(true)
                            .startedAt(Instant.now())
                            .build();
                })
                .toList();

        List<UUID> vehicleIds = jobs.stream()
                .map(job -> job.getVehicle().getId())
                .toList();
        List<Job> activeVehicleJobs =
                jobRepository.findByVehicleIdInAndStatusAndIsActiveTrue(vehicleIds, JobStatus.PROCESSING);
        if (!activeVehicleJobs.isEmpty()) {
            throw new IllegalStateException(
                    "One or more selected vehicles already has an active job: "
                            + activeVehicleJobs.stream().map(j -> j.getVehicle().getCode()).toList());
        }

        jobRepository.deactivateByWaveId(waveId);
        List<Job> saved = jobRepository.saveAll(jobs);
        for (UUID vehicleId : vehicleIds) {
            vehicleRepository.updateStatusById(vehicleId, VehicleStatus.PICKING);
        }

        wave.setStatus(WaveStatus.EXECUTING);
        waveRepository.save(wave);

        return Map.of(
                "message", "Picking started",
                "algo", normalizedAlgo,
                "waveId", wave.getId(),
                "jobsCreated", saved.size()
        );
    }

    private List<Vehicle> vehiclesForPlanning(Wave wave, Layout layout) {
        List<Vehicle> selected = wave.getSelectedVehicles() == null
                ? List.of()
                : wave.getSelectedVehicles();
        List<Vehicle> candidates = selected.isEmpty()
                ? vehicleRepository.findByLayoutIdAndStatusOrderByCodeAsc(layout.getId(), VehicleStatus.AVAILABLE)
                : selected.stream()
                        .sorted(Comparator.comparing(Vehicle::getCode))
                        .toList();
        if (candidates.isEmpty()) {
            return List.of();
        }

        List<Vehicle> wrongLayout = candidates.stream()
                .filter(vehicle -> vehicle.getLayout() == null || !layout.getId().equals(vehicle.getLayout().getId()))
                .toList();
        if (!wrongLayout.isEmpty()) {
            throw new IllegalArgumentException(
                    "Selected vehicles must belong to wave layout " + layout.getId()
                            + ". Wrong-layout vehicle codes: "
                            + wrongLayout.stream().map(Vehicle::getCode).toList());
        }

        List<UUID> ids = candidates.stream().map(Vehicle::getId).toList();
        List<Job> activeJobs = jobRepository.findByVehicleIdInAndStatusAndIsActiveTrue(ids, JobStatus.PROCESSING);
        if (!activeJobs.isEmpty()) {
            throw new IllegalArgumentException(
                    "Vehicles with active jobs cannot be planned in a new wave: "
                            + activeJobs.stream().map(j -> j.getVehicle().getCode()).toList());
        }

        List<Vehicle> unavailable = candidates.stream()
                .filter(vehicle -> vehicle.getStatus() != VehicleStatus.AVAILABLE)
                .toList();
        if (!unavailable.isEmpty()) {
            throw new IllegalArgumentException(
                    "Vehicles must be AVAILABLE before planning. Unavailable vehicle codes: "
                            + unavailable.stream().map(Vehicle::getCode).toList());
        }

        return candidates;
    }

    private JobsPreview toLightweightPreview(JobsPreview saved) {
        List<AlgoDetail> lightweightDetails = saved.getAlgoDetails() == null
                ? List.of()
                : saved.getAlgoDetails().stream()
                        .map(detail -> AlgoDetail.builder()
                                .algoName(detail.getAlgoName())
                                .estimatedPickingTime(detail.getEstimatedPickingTime())
                                .estimatedVehiclesStoppingTime(detail.getEstimatedVehiclesStoppingTime())
                                .idleSteps(detail.getIdleSteps())
                                .totalPathLength(detail.getTotalPathLength())
                                .averagePathLength(detail.getAveragePathLength())
                                .conflictsResolved(detail.getConflictsResolved())
                                .totalConstraintsAdded(detail.getTotalConstraintsAdded())
                                .jobs(null)
                                .build())
                        .toList();

        return JobsPreview.builder()
                .id(saved.getId())
                .wave(saved.getWave())
                .withoutCollisionHandlingData(saved.getWithoutCollisionHandlingData())
                .algoDetails(lightweightDetails)
                .active(saved.isActive())
                .createdAt(saved.getCreatedAt())
                .updatedAt(saved.getUpdatedAt())
                .createdBy(saved.getCreatedBy())
                .updatedBy(saved.getUpdatedBy())
                .build();
    }

    @Transactional(readOnly = true)
    public List<Carton> calculateCartonsToPick(
            List<Order> orders,
            Layout layout,
            Pos origin,
            Pos drop
    ) {
        Map<String, Integer> requiredBySku = orders.stream()
                .filter(Objects::nonNull)
                .flatMap(order -> order.getOrderLines().stream())
                .filter(line -> line.getSku() != null && line.getQuantity() > 0)
                .collect(Collectors.toMap(
                        OrderLine::getSku,
                        OrderLine::getQuantity,
                        Integer::sum,
                        LinkedHashMap::new));

        if (requiredBySku.isEmpty()) {
            return List.of();
        }

        List<Carton> result = new ArrayList<>();
        UUID layoutId = layout == null ? null : layout.getId();
        for (Map.Entry<String, Integer> entry : requiredBySku.entrySet()) {
            String sku = entry.getKey();
            int required = entry.getValue();
            List<Carton> cartons = layoutId == null
                    ? cartonRepository.findBySku(sku)
                    : cartonRepository.findBySkuAndLayoutId(sku, layoutId);
            List<Carton> available = cartons.stream()
                    .filter(c -> c.getQuantity() > 0)
                    .filter(c -> c.getCoordinate() != null)
                    .sorted(Comparator
                            .comparingInt((Carton c) -> cartonSelectionCost(c, origin, drop))
                            .thenComparing(Carton::getShelfOrder)
                            .thenComparing(Carton::getCellOrder)
                            .thenComparing(Carton::getCellLevel)
                            .thenComparing(Carton::getId))
                    .toList();
            int availableUnits = available.stream()
                    .mapToInt(Carton::getQuantity)
                    .sum();
            if (availableUnits < required) {
                throw new IllegalArgumentException(
                        "Insufficient inventory for SKU " + sku + ": required " + required
                                + ", available " + availableUnits);
            }
            int remaining = required;
            for (Carton carton : available) {
                result.add(carton);
                remaining -= carton.getQuantity();
                if (remaining <= 0) {
                    break;
                }
            }
        }
        return result;
    }

    private int cartonSelectionCost(Carton carton, Pos origin, Pos drop) {
        AlgoCarton algoCarton = toAlgoCarton(carton);
        Pos pick = com.hmd.warehouseserver.algorithm.method.GetPickPos.fromCarton(algoCarton);
        return manhattan(origin, pick) + manhattan(pick, drop);
    }

    private int manhattan(Pos a, Pos b) {
        return Math.abs(a.x() - b.x()) + Math.abs(a.y() - b.y());
    }

    private static List<Pos> collectDropZoneCells(List<List<String>> matrix) {
        List<Pos> cells = new ArrayList<>();
        for (int y = 0; y < matrix.size(); y++) {
            List<String> row = matrix.get(y);
            for (int x = 0; x < row.size(); x++) {
                if ("y".equalsIgnoreCase(row.get(x))) {
                    cells.add(new Pos(x, y));
                }
            }
        }
        return cells;
    }

    private AlgoCarton toAlgoCarton(Carton carton) {
        return new AlgoCarton(
                carton.getId().toString(),
                carton.getShelfOrder(),
                carton.getCoordinate().getX(),
                carton.getCoordinate().getY(),
                carton.getCoordinate().getZ()
        );
    }

    private AlgoDetail toAlgoDetail(String algoName, AlgoMetrics metrics, List<AlgoVehicle> vehicles) {
        return AlgoDetail.builder()
                .algoName(algoName)
                .estimatedPickingTime(metrics.estimatedPickingTime())
                .estimatedVehiclesStoppingTime(metrics.estimatedVehiclesStoppingTime())
                .idleSteps(metrics.idleSteps())
                .totalPathLength(metrics.totalPathLength())
                .averagePathLength(metrics.averagePathLength())
                .conflictsResolved(metrics.conflictsResolved())
                .totalConstraintsAdded(metrics.totalConstraintsAdded())
                .jobs(vehicles.stream().map(this::toPreviewJob).toList())
                .build();
    }

    private PreviewJob toPreviewJob(AlgoVehicle vehicle) {
        return PreviewJob.builder()
                .vehicleCode(vehicle.code())
                .cartons(vehicle.job() == null ? List.of() : vehicle.job().cartons().stream()
                        .map(c -> PreviewCarton.builder()
                                .id(c.id())
                                .shelfOrder(c.shelfOrder())
                                .coordinate(PreviewCoordinate3D.builder().x(c.x()).y(c.y()).z(c.z()).build())
                                .build())
                        .toList())
                .steps(vehicle.path() == null ? List.of() : vehicle.path().stream()
                        .map(step -> PreviewStep.builder()
                                .coordinate(PreviewCoordinate2D.builder().x(step.x()).y(step.y()).build())
                                .action(step.action())
                                .pickPos(step.pickPos() == null ? null : PreviewCoordinate2D.builder()
                                        .x(step.pickPos().x())
                                        .y(step.pickPos().y())
                                        .build())
                                .build())
                        .toList())
                .conflicts(vehicle.conflicts() == null ? List.of() : vehicle.conflicts().stream()
                        .map(group -> group.stream()
                                .map(conflict -> PreviewConflict.builder()
                                        .coordinate(PreviewCoordinate2D.builder()
                                                .x(conflict.x()).y(conflict.y()).build())
                                        .t(conflict.t())
                                        .conflictType(conflict.edge() ? "edge" : "vertex")
                                        .vehicleCode(conflict.vehicleA())
                                        .resolution("replanned")
                                        .build())
                                .toList())
                        .toList())
                .build();
    }
}

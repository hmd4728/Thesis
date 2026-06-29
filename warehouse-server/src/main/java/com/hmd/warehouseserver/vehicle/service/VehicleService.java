package com.hmd.warehouseserver.vehicle.service;

import com.hmd.warehouseserver.order.entity.OrderStatus;
import com.hmd.warehouseserver.order.repository.OrderRepository;
import com.hmd.warehouseserver.vehicle.dto.*;
import com.hmd.warehouseserver.vehicle.entity.Job;
import com.hmd.warehouseserver.vehicle.entity.JobStatus;
import com.hmd.warehouseserver.vehicle.entity.Vehicle;
import com.hmd.warehouseserver.vehicle.entity.VehicleStatus;
import com.hmd.warehouseserver.vehicle.entity.jobdata.JobCartonRef;
import com.hmd.warehouseserver.vehicle.repository.JobRepository;
import com.hmd.warehouseserver.vehicle.repository.VehicleRepository;
import com.hmd.warehouseserver.warehouse.entity.Layout;
import com.hmd.warehouseserver.warehouse.entity.XyCoordinate;
import com.hmd.warehouseserver.warehouse.repository.LayoutRepository;
import com.hmd.warehouseserver.wave.repository.WaveRepository;
import com.hmd.warehouseserver.wave.repository.JobsPreviewRepository;
import com.hmd.warehouseserver.wave.service.WaveService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class VehicleService {

    private final VehicleRepository vehicleRepository;
    private final JobRepository jobRepository;
    private final LayoutRepository layoutRepository;
    private final OrderRepository orderRepository;
    private final JobsPreviewRepository jobsPreviewRepository;
    private final WaveRepository waveRepository;
    private final WaveService waveService;

    @Transactional(readOnly = true)
    public List<VehicleResponse> getVehiclesWithJob(UUID layoutId) {
        requireLayout(layoutId);
        List<Vehicle> vehicles = vehicleRepository.findByLayoutIdOrderByCodeAsc(layoutId);
        if (vehicles.isEmpty()) {
            return List.of();
        }
        List<UUID> ids = vehicles.stream().map(Vehicle::getId).toList();
        List<Job> jobs = jobRepository.findByVehicleIdInAndStatusAndIsActiveTrue(ids, JobStatus.PROCESSING);
        Map<UUID, Job> jobByVehicleId = jobs.stream()
                .collect(Collectors.toMap(j -> j.getVehicle().getId(), Function.identity(), (a, b) -> a));
        return vehicles.stream().map(v -> toVehicleResponse(v, jobByVehicleId.get(v.getId()))).toList();
    }

    @Transactional
    public VehicleResponse createVehicle(VehicleCreateRequest request) {
        Layout layout = requireLayout(request.getLayoutId());
        if (vehicleRepository.findByLayoutIdAndCode(layout.getId(), request.getCode()).isPresent()) {
            throw new IllegalArgumentException(
                    "Vehicle code already exists on layout " + layout.getId() + ": " + request.getCode());
        }
        Vehicle v = Vehicle.builder()
                .code(request.getCode())
                .startPos(request.getStartPos())
                .status(VehicleStatus.AVAILABLE)
                .layout(layout)
                .build();
        Vehicle saved = vehicleRepository.save(v);
        return toVehicleResponse(saved, null);
    }

    @Transactional
    public VehicleResponse updateVehicle(UUID id, VehicleUpdateRequest request) {
        Vehicle v = vehicleRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Vehicle not found: " + id));
        if (request.getCode() != null && !request.getCode().equals(v.getCode())) {
            if (vehicleRepository.findByLayoutIdAndCode(v.getLayout().getId(), request.getCode()).isPresent()) {
                throw new IllegalArgumentException(
                        "Vehicle code already exists on layout " + v.getLayout().getId() + ": " + request.getCode());
            }
            v.setCode(request.getCode());
        }
        if (request.getStartPos() != null) {
            v.setStartPos(request.getStartPos());
        }
        if (request.getStatus() != null) {
            v.setStatus(request.getStatus());
        }
        Vehicle saved = vehicleRepository.save(v);
        Job job = jobRepository.findActiveByVehicleLayoutAndCodeAndStatus(
                saved.getLayout().getId(), saved.getCode(), JobStatus.PROCESSING).orElse(null);
        return toVehicleResponse(saved, job);
    }

    @Transactional
    public void deleteVehicle(UUID id) {
        Vehicle v = vehicleRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Vehicle not found: " + id));
        jobRepository.findByVehicleAndIsActiveTrue(v)
                .ifPresent(j -> jobRepository.deleteById(j.getId()));
        vehicleRepository.deleteById(id);
    }

    @Transactional
    public void clearJobs() {
        jobRepository.deleteAll();
    }

    @Transactional
    public void clearAllVehiclesAndJobs() {
        jobRepository.deleteAll();
        waveRepository.clearSelectedVehicles();
        vehicleRepository.deleteAll();
    }

    @Transactional
    public List<VehicleResponse> setupVehicles(List<String> codes, UUID layoutId) {
        Layout layout = requireLayout(layoutId);
        replaceLayoutVehicles(layout.getId());

        XyCoordinate start = layout.getVehicleStartPos();
        if (start == null) {
            throw new IllegalStateException("Layout has no vehicle start position");
        }
        List<Vehicle> toSave = new ArrayList<>();
        for (int i = 0; i < codes.size(); i++) {
            toSave.add(Vehicle.builder()
                    .code(codes.get(i))
                    .startPos(new XyCoordinate(start.getX() + i, start.getY()))
                    .status(VehicleStatus.AVAILABLE)
                    .layout(layout)
                    .build());
        }
        return vehicleRepository.saveAll(toSave).stream().map(v -> toVehicleResponse(v, null)).toList();
    }

    @Transactional
    public List<VehicleResponse> uploadVehicles(List<VehicleDto> vehicles, UUID layoutId) {
        Layout layout = requireLayout(layoutId);
        replaceLayoutVehicles(layout.getId());

        XyCoordinate depot = layout.getVehicleStartPos();
        if (depot == null) {
            throw new IllegalStateException("Layout has no vehicle start position");
        }
        int width = layout.getVehicleAreaWidth();
        int height = layout.getVehicleAreaHeight();
        if (width <= 0 || height <= 0) {
            throw new IllegalStateException("Layout vehicle area width/height must be positive for auto placement");
        }
        if (vehicles.size() > width * height) {
            throw new IllegalArgumentException("Too many vehicles for the defined depot area");
        }

        List<Vehicle> toSave = new ArrayList<>();
        for (int index = 0; index < vehicles.size(); index++) {
            VehicleDto dto = vehicles.get(index);
            int row = index / width;
            int col = index % width;
            XyCoordinate pos = dto.getStartPos() != null
                    ? dto.getStartPos()
                    : new XyCoordinate(depot.getX() + col, depot.getY() + row);
            toSave.add(Vehicle.builder()
                    .code(dto.getCode())
                    .startPos(pos)
                    .status(VehicleStatus.AVAILABLE)
                    .layout(layout)
                    .build());
        }
        return vehicleRepository.saveAll(toSave).stream().map(v -> toVehicleResponse(v, null)).toList();
    }

    @Transactional
    public Map<String, Object> updatePickProgress(UpdatePickProgressDto dto) {
        Job job = jobRepository.findActiveByVehicleLayoutAndCodeAndStatus(
                        dto.getLayoutId(), dto.getVehicleCode(), JobStatus.PROCESSING)
                .orElse(null);
        if (job == null || job.getCartons() == null) {
            return Map.of("success", false);
        }
        List<JobCartonRef> updated = job.getCartons().stream()
                .map(c -> {
                    if (c.getId().equals(dto.getCartonId())) {
                        return JobCartonRef.builder().id(c.getId()).isPicked(true).build();
                    }
                    return c;
                })
                .toList();
        job.setCartons(updated);
        jobRepository.save(job);
        return Map.of("success", true);
    }

    @Transactional
    public void finishJob(UUID layoutId, String vehicleCode) {
        Job job = jobRepository.findActiveByVehicleLayoutAndCodeAndStatus(layoutId, vehicleCode, JobStatus.PROCESSING)
                .orElseThrow(() -> new IllegalArgumentException(
                        "No active processing job for vehicle: " + vehicleCode + " on layout: " + layoutId));
        job.setStatus(JobStatus.FULFILLED);
        jobRepository.save(job);
        vehicleRepository.updateStatusById(job.getVehicle().getId(), VehicleStatus.AVAILABLE);

        UUID waveId = job.getWave().getId();
        List<Job> waveJobs = jobRepository.findByWaveId(waveId);
        boolean allFulfilled = waveJobs.stream().allMatch(j -> j.getStatus() == JobStatus.FULFILLED);
        if (allFulfilled) {
            orderRepository.updateStatusByWaveId(waveId, OrderStatus.FULFILLED);
            waveService.finishWave(waveId);
        }
    }

    private VehicleResponse toVehicleResponse(Vehicle v, Job job) {
        return VehicleResponse.builder()
                .id(v.getId())
                .code(v.getCode())
                .layoutId(v.getLayout() != null ? v.getLayout().getId() : null)
                .status(v.getStatus())
                .startPos(v.getStartPos())
                .maxSpeedCellsPerSec(v.getMaxSpeedCellsPerSec())
                .job(job == null ? null : toJobResponse(job))
                .createdAt(v.getCreatedAt())
                .updatedAt(v.getUpdatedAt())
                .build();
    }

    private Layout requireLayout(UUID layoutId) {
        if (layoutId == null) {
            throw new IllegalArgumentException("layoutId is required");
        }
        return layoutRepository.findById(layoutId)
                .orElseThrow(() -> new IllegalArgumentException("Layout not found: " + layoutId));
    }

    private void replaceLayoutVehicles(UUID layoutId) {
        jobsPreviewRepository.deleteByWaveLayoutId(layoutId);
        jobRepository.deleteByVehicleLayoutId(layoutId);
        waveRepository.clearSelectedVehiclesByLayoutId(layoutId);
        vehicleRepository.deleteAll(vehicleRepository.findByLayoutIdOrderByCodeAsc(layoutId));
        vehicleRepository.flush();
    }

    private JobResponse toJobResponse(Job j) {
        return JobResponse.builder()
                .id(j.getId())
                .waveId(j.getWave() != null ? j.getWave().getId() : null)
                .vehicleCode(j.getVehicle() != null ? j.getVehicle().getCode() : null)
                .status(j.getStatus())
                .algo(j.getAlgo())
                .cartons(j.getCartons())
                .steps(j.getSteps())
                .isActive(j.isActive())
                .conflicts(j.getConflicts())
                .startedAt(j.getStartedAt())
                .finishedAt(j.getFinishedAt())
                .createdAt(j.getCreatedAt())
                .updatedAt(j.getUpdatedAt())
                .build();
    }
}

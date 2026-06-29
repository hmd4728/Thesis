package com.hmd.warehouseserver.vehicle.dto;

import com.hmd.warehouseserver.vehicle.entity.JobStatus;
import com.hmd.warehouseserver.vehicle.entity.jobdata.JobCartonRef;
import com.hmd.warehouseserver.vehicle.entity.jobdata.JobConflictData;
import com.hmd.warehouseserver.vehicle.entity.jobdata.JobStepData;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class JobResponse {
    private UUID id;
    private UUID waveId;
    private String vehicleCode;
    private JobStatus status;
    private String algo;
    private List<JobCartonRef> cartons;
    private List<JobStepData> steps;
    private boolean isActive;
    private List<List<JobConflictData>> conflicts;
    private Instant startedAt;
    private Instant finishedAt;
    private Instant createdAt;
    private Instant updatedAt;
}

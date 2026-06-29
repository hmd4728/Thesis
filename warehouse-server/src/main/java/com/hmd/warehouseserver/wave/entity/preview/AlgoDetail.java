package com.hmd.warehouseserver.wave.entity.preview;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AlgoDetail {
    private String algoName;
    private double estimatedPickingTime;
    private double estimatedVehiclesStoppingTime;
    private int idleSteps;
    private double totalPathLength;
    private double averagePathLength;
    private List<PreviewJob> jobs;
    private int conflictsResolved;
    private int totalConstraintsAdded;
}

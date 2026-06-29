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
public class PreviewJob {
    private String vehicleCode;
    private List<PreviewCarton> cartons;
    private List<PreviewStep> steps;
    private List<List<PreviewConflict>> conflicts;
}

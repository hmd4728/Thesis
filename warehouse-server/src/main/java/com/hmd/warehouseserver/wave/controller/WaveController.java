package com.hmd.warehouseserver.wave.controller;

import com.hmd.warehouseserver.plan.service.PlanService;
import com.hmd.warehouseserver.wave.dto.CreateWaveRequest;
import com.hmd.warehouseserver.wave.dto.ManualOverrideWaveRequest;
import com.hmd.warehouseserver.wave.dto.StartPickingRequest;
import com.hmd.warehouseserver.wave.dto.WaveResponse;
import com.hmd.warehouseserver.wave.entity.JobsPreview;
import com.hmd.warehouseserver.wave.repository.JobsPreviewRepository;
import com.hmd.warehouseserver.wave.service.WaveService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/waves")
@RequiredArgsConstructor
@Tag(name = "Wave", description = "Wave picking lifecycle and plan generation.")
public class WaveController {

    private final WaveService waveService;
    private final PlanService planService;
    private final JobsPreviewRepository jobsPreviewRepository;

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN','WAREHOUSE_MANAGER','OPERATOR')")
    @Operation(summary = "List all waves", description = "Returns all waves ordered by creation date descending.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Wave list returned")
    })
    public ResponseEntity<List<WaveResponse>> listWaves() {
        return ResponseEntity.ok(waveService.listWaves());
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN','WAREHOUSE_MANAGER','OPERATOR')")
    @Operation(summary = "Create a wave", description = "Creates a new wave from a list of PENDING order IDs.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Wave created"),
            @ApiResponse(responseCode = "400", description = "Invalid request or orders not in PENDING status")
    })
    public ResponseEntity<WaveResponse> createWave(@Valid @RequestBody CreateWaveRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(waveService.createWave(request));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','WAREHOUSE_MANAGER','OPERATOR')")
    @Operation(summary = "Get a wave by ID")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Wave found"),
            @ApiResponse(responseCode = "404", description = "Wave not found")
    })
    public ResponseEntity<WaveResponse> getWave(@PathVariable UUID id) {
        return ResponseEntity.ok(waveService.getWave(id));
    }

    @PatchMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','WAREHOUSE_MANAGER','OPERATOR')")
    @Operation(
            summary = "Manually override wave scheduling",
            description = "Replaces order IDs and/or selected AGV IDs for a DRAFT wave before preview generation.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Wave override applied"),
            @ApiResponse(responseCode = "400", description = "Invalid order or vehicle selection"),
            @ApiResponse(responseCode = "409", description = "Wave is not in DRAFT status")
    })
    public ResponseEntity<WaveResponse> overrideWave(
            @PathVariable UUID id,
            @Valid @RequestBody ManualOverrideWaveRequest request) {
        return ResponseEntity.ok(waveService.overrideWave(id, request));
    }

    @PostMapping("/{id}/preview-plan")
    @PreAuthorize("hasAnyRole('ADMIN','WAREHOUSE_MANAGER','OPERATOR')")
    @Operation(
            summary = "Generate picking plan preview",
            description = "Runs the picking plan algorithm for the wave and stores the preview. Wave must be in DRAFT status.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Preview generated"),
            @ApiResponse(responseCode = "400", description = "Wave not in DRAFT status or missing data")
    })
    public ResponseEntity<JobsPreview> generatePreview(@PathVariable UUID id) {
        return ResponseEntity.ok(planService.previewPlan(id));
    }

    @GetMapping("/{id}/preview-plan")
    @PreAuthorize("hasAnyRole('ADMIN','WAREHOUSE_MANAGER','OPERATOR')")
    @Operation(
            summary = "Read stored preview plan",
            description = "Returns the stored preview plans for a wave without triggering computation.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Previews returned (may be empty)")
    })
    public ResponseEntity<List<JobsPreview>> getPreview(@PathVariable UUID id) {
        return ResponseEntity.ok(jobsPreviewRepository.findByWaveId(id));
    }

    @PostMapping("/{id}/start-picking")
    @PreAuthorize("hasAnyRole('ADMIN','WAREHOUSE_MANAGER','OPERATOR')")
    @Operation(
            summary = "Start picking for a wave",
            description = "Creates job assignments from the stored preview and moves vehicles to PICKING. Wave must be in READY status.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Picking started"),
            @ApiResponse(responseCode = "400", description = "Wave not in READY status or no active preview")
    })
    public ResponseEntity<Map<String, Object>> startPicking(
            @PathVariable UUID id,
            @Valid @RequestBody StartPickingRequest request) {
        return ResponseEntity.ok(planService.startPicking(id, request.getAlgo()));
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasAnyRole('ADMIN','WAREHOUSE_MANAGER','OPERATOR')")
    @Operation(
            summary = "Cancel a wave",
            description = "Cancels a DRAFT or READY wave and returns its orders to PENDING status.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Wave cancelled"),
            @ApiResponse(responseCode = "400", description = "Wave cannot be cancelled in its current status")
    })
    public ResponseEntity<Void> cancelWave(@PathVariable UUID id) {
        waveService.cancelWave(id);
        return ResponseEntity.noContent().build();
    }
}

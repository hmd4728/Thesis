package com.hmd.warehouseserver.scheduler.controller;

import com.hmd.warehouseserver.scheduler.dto.SchedulerPolicyRequest;
import com.hmd.warehouseserver.scheduler.dto.SchedulerPolicyResponse;
import com.hmd.warehouseserver.scheduler.dto.SchedulerRunResponse;
import com.hmd.warehouseserver.scheduler.service.SchedulerService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/scheduler")
@RequiredArgsConstructor
@Tag(name = "Scheduler", description = "Real-time wave scheduling policy and manual run controls.")
public class SchedulerController {

    private final SchedulerService schedulerService;

    @GetMapping("/policies")
    @PreAuthorize("hasAnyRole('ADMIN','WAREHOUSE_MANAGER','OPERATOR')")
    @Operation(summary = "Get active scheduler policy")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Scheduler policy returned")
    })
    public ResponseEntity<SchedulerPolicyResponse> getPolicy() {
        return ResponseEntity.ok(schedulerService.getPolicy());
    }

    @PostMapping("/policies")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Update scheduler policy")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Scheduler policy updated"),
            @ApiResponse(responseCode = "400", description = "Invalid scheduler policy")
    })
    public ResponseEntity<SchedulerPolicyResponse> savePolicy(
            @Valid @RequestBody SchedulerPolicyRequest request) {
        return ResponseEntity.ok(schedulerService.savePolicy(request));
    }

    @PostMapping("/run")
    @PreAuthorize("hasAnyRole('ADMIN','WAREHOUSE_MANAGER')")
    @Operation(summary = "Run one scheduling cycle now")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Scheduling cycle completed")
    })
    public ResponseEntity<SchedulerRunResponse> runOnce() {
        return ResponseEntity.ok(schedulerService.runSchedulingCycle());
    }
}

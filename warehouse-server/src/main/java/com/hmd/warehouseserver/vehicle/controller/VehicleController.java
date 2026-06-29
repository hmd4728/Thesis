package com.hmd.warehouseserver.vehicle.controller;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hmd.warehouseserver.vehicle.dto.*;
import com.hmd.warehouseserver.vehicle.service.VehicleService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/vehicle")
@RequiredArgsConstructor
@Tag(name = "Vehicle", description = "AGV vehicle and job management. Vehicles are assigned to waves via jobs; each job tracks pick steps, conflicts, and carton progress.")
public class VehicleController {

    private final VehicleService vehicleService;
    private final ObjectMapper objectMapper;

    @GetMapping("/list")
    @PreAuthorize("hasAnyRole('ADMIN','WAREHOUSE_MANAGER','OPERATOR')")
    @Operation(summary = "List vehicles with jobs", description = "Returns vehicles for the selected layout with their active PROCESSING jobs attached.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Vehicle list returned")
    })
    public ResponseEntity<List<VehicleResponse>> list(
            @RequestParam("layoutId") UUID layoutId) {
        return ResponseEntity.ok(vehicleService.getVehiclesWithJob(layoutId));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN','WAREHOUSE_MANAGER')")
    @Operation(summary = "Create a vehicle", description = "Creates a single vehicle with a unique code and start position.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Vehicle created"),
            @ApiResponse(responseCode = "400", description = "Duplicate vehicle code or validation error")
    })
    public ResponseEntity<VehicleResponse> create(@Valid @RequestBody VehicleCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(vehicleService.createVehicle(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','WAREHOUSE_MANAGER')")
    @Operation(summary = "Update a vehicle", description = "Partial update — only supplied fields (code, startPos, status) are changed.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Vehicle updated"),
            @ApiResponse(responseCode = "400", description = "Vehicle not found or duplicate code")
    })
    public ResponseEntity<VehicleResponse> update(
            @Parameter(description = "Vehicle UUID") @PathVariable UUID id,
            @Valid @RequestBody VehicleUpdateRequest request) {
        return ResponseEntity.ok(vehicleService.updateVehicle(id, request));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','WAREHOUSE_MANAGER')")
    @Operation(summary = "Delete a vehicle", description = "Deletes the vehicle and cascade-deletes its active jobs.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Vehicle deleted"),
            @ApiResponse(responseCode = "400", description = "Vehicle not found")
    })
    public ResponseEntity<Void> delete(@Parameter(description = "Vehicle UUID") @PathVariable UUID id) {
        vehicleService.deleteVehicle(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/setup-vehicles")
    @PreAuthorize("hasAnyRole('ADMIN','WAREHOUSE_MANAGER')")
    @Operation(summary = "Setup vehicles from layout", description = "Creates vehicles positioned on the selected layout's depot grid.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Vehicles created"),
            @ApiResponse(responseCode = "400", description = "Layout not found or missing depot position")
    })
    public ResponseEntity<List<VehicleResponse>> setupVehicles(@Valid @RequestBody SetupVehiclesRequest request) {
        return ResponseEntity.ok(vehicleService.setupVehicles(request.getCodes(), request.getLayoutId()));
    }

    @PostMapping(value = "/upload-vehicles", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('ADMIN','WAREHOUSE_MANAGER')")
    @Operation(summary = "Upload vehicles from file", description = "Parses a JSON file of vehicle DTOs. Vehicles without a startPos are auto-positioned on the selected layout's depot grid.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Vehicles uploaded"),
            @ApiResponse(responseCode = "400", description = "Parse error, layout not found, or too many vehicles for depot area")
    })
    public ResponseEntity<List<VehicleResponse>> uploadVehicles(
            @Parameter(description = "JSON file containing vehicle definitions") @RequestParam("file") MultipartFile file,
            @RequestParam("layoutId") UUID layoutId) throws IOException {
        String json = new String(file.getBytes(), StandardCharsets.UTF_8);
        List<VehicleDto> vehicles = objectMapper.readValue(json, new TypeReference<List<VehicleDto>>() {});
        return ResponseEntity.ok(vehicleService.uploadVehicles(vehicles, layoutId));
    }

    @PostMapping("/update-pick-progress")
    @PreAuthorize("hasAnyRole('ADMIN','OPERATOR')")
    @Operation(summary = "Update pick progress", description = "Marks a single carton as picked in the vehicle's active PROCESSING job.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Carton marked as picked"),
            @ApiResponse(responseCode = "400", description = "No active job or carton not found in job")
    })
    public ResponseEntity<Map<String, Object>> updatePickProgress(@Valid @RequestBody UpdatePickProgressDto dto) {
        return ResponseEntity.ok(vehicleService.updatePickProgress(dto));
    }

    @PostMapping("/layouts/{layoutId}/finish-job/{vehicleCode}")
    @PreAuthorize("hasAnyRole('ADMIN','OPERATOR')")
    @Operation(summary = "Finish a job", description = "Marks the vehicle's active job as FULFILLED, sets the vehicle to AVAILABLE, and cascades status updates to the parent order and wave if all jobs are complete.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Job finished"),
            @ApiResponse(responseCode = "400", description = "No active PROCESSING job for vehicle")
    })
    public ResponseEntity<Void> finishJob(
            @Parameter(description = "Layout UUID") @PathVariable UUID layoutId,
            @Parameter(description = "Vehicle code") @PathVariable String vehicleCode) {
        vehicleService.finishJob(layoutId, vehicleCode);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Clear all vehicles and jobs", description = "Deletes every vehicle and job in the system. Admin-only destructive operation.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "All vehicles and jobs deleted")
    })
    public ResponseEntity<Map<String, String>> clearAll() {
        vehicleService.clearAllVehiclesAndJobs();
        return ResponseEntity.ok(Map.of("message", "All vehicles and jobs deleted"));
    }
}

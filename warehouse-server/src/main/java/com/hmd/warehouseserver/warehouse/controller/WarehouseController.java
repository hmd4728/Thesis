package com.hmd.warehouseserver.warehouse.controller;

import com.hmd.warehouseserver.warehouse.dto.*;
import com.hmd.warehouseserver.warehouse.service.WarehouseService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.parameters.RequestBody;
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
import java.util.UUID;

@RestController
@RequestMapping("/api/warehouse")
@RequiredArgsConstructor
@Tag(name = "Warehouse",
        description = "Layout and block management. Layouts are warehouse floor plans; operational data carries a layout foreign key.")
public class WarehouseController {

    private final WarehouseService warehouseService;


    @GetMapping("/layouts")
    @PreAuthorize("hasAnyRole('ADMIN','WAREHOUSE_MANAGER','OPERATOR')")
    @Operation(
            summary = "List all layouts",
            description = "Returns every layout in the database, most recently created first. The response is a lightweight summary; use GET /layouts/{id} for the full matrix and block list.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "List of layouts (possibly empty)",
                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                            schema = @Schema(implementation = LayoutSummary.class)))
    })
    public ResponseEntity<List<LayoutSummary>> listLayouts() {
        return ResponseEntity.ok(warehouseService.listLayouts());
    }

    @PostMapping("/layouts")
    @PreAuthorize("hasAnyRole('ADMIN','WAREHOUSE_MANAGER')")
    @Operation(
            summary = "Create a layout from a JSON body",
            description = "Persists a new layout with the supplied matrix, depot, drop zone, AGV-area dimensions, timing parameters, and optional blocks.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Layout created",
                    content = @Content(schema = @Schema(implementation = LayoutResponse.class))),
            @ApiResponse(responseCode = "400", description = "Validation error (e.g. matrix empty, depot on a shelf cell, dimensions out of bounds)")
    })
    public ResponseEntity<LayoutResponse> createLayout(
            @Valid @org.springframework.web.bind.annotation.RequestBody CreateLayoutRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(warehouseService.createLayout(request));
    }

    @PostMapping(value = "/layouts/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('ADMIN','WAREHOUSE_MANAGER')")
    @Operation(
            summary = "Create a layout from a text file upload",
            description = "Parses a plain-text layout file. Recognised keys: `startPos:`, `dropPos:`, `vehicleAreaWidth:`, `vehicleAreaHeight:`, `cellMovingTime:`, `pickingTime:`. Lines containing only cell-alphabet tokens are read as matrix rows. The `name` query parameter overrides the auto-derived name from the file name.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Layout created from upload",
                    content = @Content(schema = @Schema(implementation = UploadLayoutResponse.class))),
            @ApiResponse(responseCode = "400", description = "Parsing error or layout validation error")
    })
    public ResponseEntity<UploadLayoutResponse> uploadLayout(
            @Parameter(description = "Text file containing the layout definition")
            @RequestParam("file") MultipartFile file,
            @Parameter(description = "Layout name; if absent, derived from the file name")
            @RequestParam(value = "name", required = false) String name
    ) throws IOException {
        String content = new String(file.getBytes(), StandardCharsets.UTF_8);
        String resolvedName = (name != null && !name.isBlank())
                ? name
                : defaultNameFromFile(file.getOriginalFilename());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(warehouseService.uploadLayoutFromText(resolvedName, content));
    }

    @GetMapping("/layouts/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','WAREHOUSE_MANAGER','OPERATOR')")
    @Operation(
            summary = "Get a layout by id",
            description = "Returns the full layout (matrix, depot, drop, timings, blocks).")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Layout found",
                    content = @Content(schema = @Schema(implementation = LayoutResponse.class))),
            @ApiResponse(responseCode = "400", description = "Layout not found")
    })
    public ResponseEntity<LayoutResponse> getLayout(@PathVariable UUID id) {
        return ResponseEntity.ok(warehouseService.getLayoutById(id));
    }

    @DeleteMapping("/layouts/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','WAREHOUSE_MANAGER')")
    @Operation(
            summary = "Delete a layout",
            description = "Removes the layout and its blocks.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Layout deleted"),
            @ApiResponse(responseCode = "400", description = "Layout not found")
    })
    public ResponseEntity<Void> deleteLayout(@PathVariable UUID id) {
        warehouseService.deleteLayout(id);
        return ResponseEntity.noContent().build();
    }


    @GetMapping("/layouts/{layoutId}/blocks")
    @PreAuthorize("hasAnyRole('ADMIN','WAREHOUSE_MANAGER','OPERATOR')")
    @Operation(
            summary = "List blocks of a layout",
            description = "Returns the shelf blocks belonging to the selected layout, ordered by `blockOrder`.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Block list (possibly empty)"),
            @ApiResponse(responseCode = "400", description = "Layout not found")
    })
    public ResponseEntity<List<BlockResponse>> getBlocks(@PathVariable UUID layoutId) {
        return ResponseEntity.ok(warehouseService.getLayoutBlocks(layoutId));
    }

    @PostMapping("/layouts/{layoutId}/blocks/setup")
    @PreAuthorize("hasAnyRole('ADMIN','WAREHOUSE_MANAGER')")
    @Operation(
            summary = "Replace the blocks of a layout",
            description = "Deletes every existing block of the selected layout and persists the supplied list. The endpoint is replace-on-call; the request body must contain the complete intended set of blocks.")
    @RequestBody(content = @Content(examples = @ExampleObject(value = """
            {
              "blocks": [
                {"rootXCoordinate": 1, "rootYCoordinate": 1, "direction": "HORIZONTAL", "numberOfShelf": 4, "blockOrder": 1},
                {"rootXCoordinate": 1, "rootYCoordinate": 6, "direction": "HORIZONTAL", "numberOfShelf": 4, "blockOrder": 2}
              ]
            }""")))
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Blocks replaced",
                    content = @Content(schema = @Schema(implementation = BlockResponse.class))),
            @ApiResponse(responseCode = "400", description = "Layout not found or invalid block payload")
    })
    public ResponseEntity<List<BlockResponse>> setupBlocks(
            @PathVariable UUID layoutId,
            @Valid @org.springframework.web.bind.annotation.RequestBody SetupBlocksRequest request
    ) {
        return ResponseEntity.ok(warehouseService.setupBlocks(layoutId, request));
    }


    private static String defaultNameFromFile(String originalFilename) {
        if (originalFilename == null || originalFilename.isBlank()) {
            return "layout-" + System.currentTimeMillis();
        }
        int dot = originalFilename.lastIndexOf('.');
        return dot > 0 ? originalFilename.substring(0, dot) : originalFilename;
    }
}

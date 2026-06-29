package com.hmd.warehouseserver.inventory.controller;

import com.hmd.warehouseserver.common.dto.PaginatedResponse;
import com.hmd.warehouseserver.inventory.dto.*;
import com.hmd.warehouseserver.inventory.service.InventoryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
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
@RequestMapping("/api/inventory")
@RequiredArgsConstructor
@Tag(name = "Inventory", description = "Product and carton management. Cartons are physical units placed on warehouse shelves; each carries a SKU, a 4-level logical address (block/shelf/cell/level), and a 3D grid coordinate.")
public class InventoryController {

    private final InventoryService inventoryService;


    @GetMapping("/products")
    @PreAuthorize("hasAnyRole('ADMIN','WAREHOUSE_MANAGER','OPERATOR')")
    @Operation(summary = "List products (paginated)", description = "Returns a paginated list of all products in the catalogue.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Page of products returned successfully")
    })
    public ResponseEntity<PaginatedResponse<ProductResponse>> listProducts(
            @Parameter(description = "1-based page number") @RequestParam(defaultValue = "1") int page,
            @Parameter(description = "Page size") @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(inventoryService.getPaginatedProducts(page, size));
    }

    @GetMapping("/products/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','WAREHOUSE_MANAGER','OPERATOR')")
    @Operation(summary = "Get product by ID", description = "Returns a single product by its UUID.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Product found"),
            @ApiResponse(responseCode = "400", description = "Product not found")
    })
    public ResponseEntity<ProductResponse> getProduct(
            @Parameter(description = "Product UUID") @PathVariable UUID id) {
        return ResponseEntity.ok(inventoryService.getProduct(id));
    }

    @PostMapping("/products")
    @PreAuthorize("hasAnyRole('ADMIN','WAREHOUSE_MANAGER')")
    @Operation(summary = "Create product", description = "Creates a new product in the catalogue. If 'unit' is omitted it defaults to 'pcs'.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Product created"),
            @ApiResponse(responseCode = "400", description = "Validation error")
    })
    public ResponseEntity<ProductResponse> createProduct(@Valid @RequestBody ProductDto dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(inventoryService.createProduct(dto));
    }

    @PatchMapping("/products/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','WAREHOUSE_MANAGER')")
    @Operation(summary = "Update product", description = "Updates an existing product. Omitted optional fields (description, unit) are preserved from the existing record when null.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Product updated"),
            @ApiResponse(responseCode = "400", description = "Validation error or product not found")
    })
    public ResponseEntity<ProductResponse> updateProduct(
            @Parameter(description = "Product UUID") @PathVariable UUID id,
            @Valid @RequestBody ProductDto dto) {
        return ResponseEntity.ok(inventoryService.updateProduct(id, dto));
    }

    @DeleteMapping("/products/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','WAREHOUSE_MANAGER')")
    @Operation(summary = "Delete product", description = "Deletes a product by its UUID.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Product deleted"),
            @ApiResponse(responseCode = "400", description = "Product not found")
    })
    public ResponseEntity<Void> deleteProduct(
            @Parameter(description = "Product UUID") @PathVariable UUID id) {
        inventoryService.deleteProduct(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/products/import")
    @PreAuthorize("hasAnyRole('ADMIN','WAREHOUSE_MANAGER')")
    @Operation(summary = "Bulk import products", description = "Accepts a JSON array of product DTOs. The frontend is responsible for parsing any source file and sending a plain JSON array in the request body.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Products imported"),
            @ApiResponse(responseCode = "400", description = "Validation error")
    })
    public ResponseEntity<List<ProductResponse>> importProducts(
            @Valid @RequestBody List<ProductDto> products) {
        return ResponseEntity.status(HttpStatus.CREATED).body(inventoryService.importProducts(products));
    }


    @GetMapping("/cartons")
    @PreAuthorize("hasAnyRole('ADMIN','WAREHOUSE_MANAGER','OPERATOR')")
    @Operation(summary = "List cartons", description = "Returns cartons across every layout, or only cartons for `layoutId` when supplied.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Carton list returned")
    })
    public ResponseEntity<List<CartonResponse>> getAllCartons(
            @RequestParam(value = "layoutId", required = false) UUID layoutId) {
        return ResponseEntity.ok(inventoryService.getAllCartons(layoutId));
    }

    @GetMapping("/cartons/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','WAREHOUSE_MANAGER','OPERATOR')")
    @Operation(summary = "Get carton by ID", description = "Returns a single carton by its UUID.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Carton found"),
            @ApiResponse(responseCode = "400", description = "Carton not found")
    })
    public ResponseEntity<CartonResponse> getCarton(
            @Parameter(description = "Carton UUID") @PathVariable UUID id) {
        return ResponseEntity.ok(inventoryService.getCarton(id));
    }

    @GetMapping("/cartons/by-sku/{sku}")
    @PreAuthorize("hasAnyRole('ADMIN','WAREHOUSE_MANAGER','OPERATOR')")
    @Operation(summary = "Get cartons by SKU", description = "Returns all cartons that carry the given SKU, across all layouts.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Carton list returned")
    })
    public ResponseEntity<List<CartonResponse>> getCartonsBySku(
            @Parameter(description = "Product SKU") @PathVariable String sku) {
        return ResponseEntity.ok(inventoryService.getProductCartons(sku));
    }

    @PostMapping("/cartons")
    @PreAuthorize("hasAnyRole('ADMIN','WAREHOUSE_MANAGER')")
    @Operation(summary = "Create carton", description = "Creates a new carton on the supplied layoutId.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Carton created"),
            @ApiResponse(responseCode = "400", description = "Validation error")
    })
    public ResponseEntity<CartonResponse> createCarton(@Valid @RequestBody CartonDto dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(inventoryService.createCarton(dto));
    }

    @PatchMapping("/cartons/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','WAREHOUSE_MANAGER')")
    @Operation(summary = "Update carton", description = "Updates an existing carton on the supplied layoutId.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Carton updated"),
            @ApiResponse(responseCode = "400", description = "Validation error or carton not found")
    })
    public ResponseEntity<CartonResponse> updateCarton(
            @Parameter(description = "Carton UUID") @PathVariable UUID id,
            @Valid @RequestBody CartonDto dto) {
        return ResponseEntity.ok(inventoryService.updateCarton(id, dto));
    }

    @DeleteMapping("/cartons/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','WAREHOUSE_MANAGER')")
    @Operation(summary = "Delete carton", description = "Deletes a carton by its UUID.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Carton deleted"),
            @ApiResponse(responseCode = "400", description = "Carton not found")
    })
    public ResponseEntity<Void> deleteCarton(
            @Parameter(description = "Carton UUID") @PathVariable UUID id) {
        inventoryService.deleteCarton(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/cartons/import")
    @PreAuthorize("hasAnyRole('ADMIN','WAREHOUSE_MANAGER')")
    @Operation(summary = "Bulk import cartons", description = "Accepts a JSON array of carton DTOs. Each carton must include layoutId.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Cartons imported"),
            @ApiResponse(responseCode = "400", description = "Validation error")
    })
    public ResponseEntity<List<CartonResponse>> importCartons(
            @Valid @RequestBody List<CartonDto> cartons) {
        return ResponseEntity.status(HttpStatus.CREATED).body(inventoryService.importCartons(cartons));
    }


    @DeleteMapping
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Clear inventory", description = "Deletes all cartons and products. Does not cascade to orders or vehicles.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Inventory cleared")
    })
    public ResponseEntity<Map<String, String>> clearInventory() {
        inventoryService.clearInventory();
        return ResponseEntity.ok(Map.of("message", "Inventory cleared"));
    }
}

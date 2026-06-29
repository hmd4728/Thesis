package com.hmd.warehouseserver.order.controller;

import com.hmd.warehouseserver.common.dto.PaginatedResponse;
import com.hmd.warehouseserver.order.dto.OrderCreateRequest;
import com.hmd.warehouseserver.order.dto.OrderResponse;
import com.hmd.warehouseserver.order.dto.OrderUpdateRequest;
import com.hmd.warehouseserver.order.entity.OrderStatus;
import com.hmd.warehouseserver.order.service.OrderService;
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
@RequestMapping("/api/orders")
@RequiredArgsConstructor
@Tag(name = "Order", description = "Customer order management.")
public class OrderController {

    private final OrderService orderService;

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN','WAREHOUSE_MANAGER','OPERATOR')")
    @Operation(summary = "List orders (paginated)", description = "Returns a paginated list of orders. Optionally filter by status.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Order list returned")
    })
    public ResponseEntity<PaginatedResponse<OrderResponse>> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(orderService.getPaginatedOrders(page, size));
    }

    @GetMapping("/pending")
    @PreAuthorize("hasAnyRole('ADMIN','WAREHOUSE_MANAGER','OPERATOR')")
    @Operation(summary = "List pending orders", description = "Returns all orders with PENDING status.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Pending orders returned")
    })
    public ResponseEntity<List<OrderResponse>> listPending() {
        return ResponseEntity.ok(orderService.getOrdersByStatus(OrderStatus.PENDING));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','WAREHOUSE_MANAGER','OPERATOR')")
    @Operation(summary = "Get order by ID")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Order found"),
            @ApiResponse(responseCode = "404", description = "Order not found")
    })
    public ResponseEntity<OrderResponse> getOne(@PathVariable UUID id) {
        return ResponseEntity.ok(orderService.getOrder(id));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN','WAREHOUSE_MANAGER','OPERATOR')")
    @Operation(summary = "Create an order")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Order created"),
            @ApiResponse(responseCode = "400", description = "Invalid request")
    })
    public ResponseEntity<OrderResponse> create(@Valid @RequestBody OrderCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(orderService.createOrder(request));
    }

    @PatchMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','WAREHOUSE_MANAGER','OPERATOR')")
    @Operation(summary = "Update an order", description = "Partial update — only supplied fields are changed.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Order updated"),
            @ApiResponse(responseCode = "404", description = "Order not found")
    })
    public ResponseEntity<OrderResponse> update(
            @PathVariable UUID id,
            @Valid @RequestBody OrderUpdateRequest request) {
        return ResponseEntity.ok(orderService.updateOrder(id, request));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','WAREHOUSE_MANAGER')")
    @Operation(summary = "Delete an order by ID")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Order deleted"),
            @ApiResponse(responseCode = "404", description = "Order not found")
    })
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        orderService.deleteOrder(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/import")
    @PreAuthorize("hasAnyRole('ADMIN','WAREHOUSE_MANAGER')")
    @Operation(summary = "Import orders (additive)", description = "Imports a JSON list of orders. Does NOT delete existing orders.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Orders imported"),
            @ApiResponse(responseCode = "400", description = "Invalid request body")
    })
    public ResponseEntity<List<OrderResponse>> importOrders(@Valid @RequestBody List<OrderCreateRequest> orders) {
        return ResponseEntity.status(HttpStatus.CREATED).body(orderService.uploadOrders(orders));
    }

    @DeleteMapping
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Clear all orders", description = "Deletes all orders from the system.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "All orders cleared")
    })
    public ResponseEntity<Map<String, String>> clearAll() {
        orderService.clearOrders();
        return ResponseEntity.ok(Map.of("message", "All orders cleared"));
    }
}

package com.hmd.warehouseserver.order.dto;

import com.hmd.warehouseserver.order.entity.OrderStatus;
import jakarta.validation.Valid;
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
public class OrderUpdateRequest {

    private Instant arrivalTime;

    private OrderStatus status;

    private UUID waveId;

    private UUID layoutId;

    @Valid
    private List<OrderlineRequest> orderlines;
}

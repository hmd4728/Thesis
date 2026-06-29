package com.hmd.warehouseserver.order.dto;

import com.hmd.warehouseserver.order.entity.OrderStatus;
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
public class OrderResponse {
    private UUID id;
    private String code;
    private UUID layoutId;
    private Instant arrivalTime;
    private OrderStatus status;
    private UUID waveId;
    private List<OrderlineResponse> orderlines;
    private Instant createdAt;
    private Instant updatedAt;
    private String createdBy;
    private String updatedBy;
}

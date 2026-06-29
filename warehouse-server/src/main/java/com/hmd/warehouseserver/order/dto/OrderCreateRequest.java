package com.hmd.warehouseserver.order.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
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
public class OrderCreateRequest {

    private Instant arrivalTime;

    @jakarta.validation.constraints.NotNull
    private UUID layoutId;

    @NotEmpty
    @Valid
    private List<OrderlineRequest> orderlines;
}

package com.hmd.warehouseserver.inventory.dto;

import com.hmd.warehouseserver.common.entity.XyzCoordinate;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CartonResponse {
    private UUID id;
    private String sku;
    private int quantity;
    private int blockOrder;
    private int shelfOrder;
    private int cellOrder;
    private int cellLevel;
    private XyzCoordinate coordinate;
    private UUID layoutId;
    private Instant createdAt;
    private Instant updatedAt;
    private String createdBy;
    private String updatedBy;
}

package com.hmd.warehouseserver.warehouse.dto;

import com.hmd.warehouseserver.warehouse.entity.XyCoordinate;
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
public class LayoutResponse {

    private UUID id;
    private String name;
    private List<List<String>> matrix;
    private XyCoordinate vehicleStartPos;
    private XyCoordinate vehicleDropPos;
    private int vehicleAreaWidth;
    private int vehicleAreaHeight;
    private double vehicleCellMovingTime;
    private double vehiclePickingTime;
    private Instant createdAt;
    private Instant updatedAt;
    private String createdBy;
    private String updatedBy;
    private List<BlockResponse> blocks;
}

package com.hmd.warehouseserver.warehouse.dto;

import com.hmd.warehouseserver.warehouse.entity.XyCoordinate;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.UUID;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UploadLayoutResponse {

    private UUID id;
    private String name;
    private String message;
    private List<List<String>> matrix;
    private XyCoordinate startPos;
    private XyCoordinate dropPos;
    private int vehicleAreaWidth;
    private int vehicleAreaHeight;
    private double vehicleCellMovingTime;
    private double vehiclePickingTime;
}

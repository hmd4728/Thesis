package com.hmd.warehouseserver.warehouse.dto;

import com.hmd.warehouseserver.warehouse.entity.BlockDirection;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BlockResponse {

    private UUID id;
    private int rootXCoordinate;
    private int rootYCoordinate;
    private BlockDirection direction;
    private int numberOfShelf;
    private int blockOrder;
}

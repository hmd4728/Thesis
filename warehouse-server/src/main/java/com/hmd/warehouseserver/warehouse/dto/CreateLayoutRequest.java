package com.hmd.warehouseserver.warehouse.dto;

import com.hmd.warehouseserver.warehouse.entity.XyCoordinate;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Request body for {@code POST /api/warehouse/layouts}. Creates a new layout
 * from a JSON payload; the {@code uploadLayout} text-file route still exists
 * and produces an equivalent row through {@link
 * com.hmd.warehouseserver.warehouse.service.WarehouseService#uploadLayoutFromText}.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class CreateLayoutRequest {

    @NotBlank
    @Size(max = 128)
    private String name;

    @NotEmpty
    private List<List<String>> matrix;

    @NotNull
    @Valid
    private XyCoordinate vehicleStartPos;

    @NotNull
    @Valid
    private XyCoordinate vehicleDropPos;

    @PositiveOrZero
    private int vehicleAreaWidth;

    @PositiveOrZero
    private int vehicleAreaHeight;

    @PositiveOrZero
    private double vehicleCellMovingTime;

    @PositiveOrZero
    private double vehiclePickingTime;

    /** Optional. If supplied, blocks are persisted in the same transaction. */
    @Valid
    private List<BlockDto> blocks;

}

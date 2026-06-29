package com.hmd.warehouseserver.warehouse.dto;

import com.hmd.warehouseserver.warehouse.entity.BlockDirection;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class BlockDto {

    @NotNull
    @Min(0)
    private Integer rootXCoordinate;

    @NotNull
    @Min(0)
    private Integer rootYCoordinate;

    @NotNull
    private BlockDirection direction;

    @NotNull
    @Min(1)
    private Integer numberOfShelf;

    @NotNull
    @Min(1)
    private Integer blockOrder;
}

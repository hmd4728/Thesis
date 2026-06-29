package com.hmd.warehouseserver.inventory.dto;

import com.hmd.warehouseserver.common.entity.XyzCoordinate;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CartonDto {

    @NotBlank
    private String sku;

    @NotNull
    @Min(0)
    private Integer quantity;

    @NotNull
    @Min(0)
    private Integer blockOrder;

    @NotNull
    @Min(0)
    private Integer shelfOrder;

    @NotNull
    @Min(0)
    private Integer cellOrder;

    @NotNull
    @Min(0)
    private Integer cellLevel;

    @NotNull
    private XyzCoordinate coordinate;

    private UUID layoutId;
}

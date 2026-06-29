package com.hmd.warehouseserver.inventory.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;


@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProductDto {

    @NotBlank
    private String sku;

    @NotBlank
    private String name;

    private String description;

    private String unit;

    @NotNull
    @Min(0)
    private Integer quantity;
}

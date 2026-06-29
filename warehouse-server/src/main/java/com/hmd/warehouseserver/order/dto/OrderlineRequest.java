package com.hmd.warehouseserver.order.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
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
public class OrderlineRequest {

    @NotBlank
    @JsonProperty("sku")
    @JsonAlias({"productId"})
    private String sku;

    @NotNull
    @Min(1)
    private Integer quantity;
}

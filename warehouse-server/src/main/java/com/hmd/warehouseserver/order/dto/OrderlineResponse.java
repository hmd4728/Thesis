package com.hmd.warehouseserver.order.dto;

import com.hmd.warehouseserver.inventory.dto.ProductResponse;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OrderlineResponse {
    private String sku;
    private int quantity;
    private ProductResponse product;
}

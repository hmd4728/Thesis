package com.hmd.warehouseserver.common.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PaginatedResponse<T> {
    private int page;
    private int size;
    private long total;
    private int totalPages;
    private List<T> data;
}

package com.hmd.warehouseserver.inventory.service;

import com.hmd.warehouseserver.common.dto.PaginatedResponse;
import com.hmd.warehouseserver.inventory.dto.*;
import com.hmd.warehouseserver.inventory.entity.Carton;
import com.hmd.warehouseserver.inventory.entity.Product;
import com.hmd.warehouseserver.inventory.repository.CartonRepository;
import com.hmd.warehouseserver.inventory.repository.ProductRepository;
import com.hmd.warehouseserver.warehouse.entity.Layout;
import com.hmd.warehouseserver.warehouse.repository.LayoutRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class InventoryService {

    private final ProductRepository productRepository;
    private final CartonRepository cartonRepository;
    private final LayoutRepository layoutRepository;


    public PaginatedResponse<ProductResponse> getPaginatedProducts(int page, int size) {
        Page<Product> p = productRepository.findAll(PageRequest.of(Math.max(0, page - 1), size));
        return PaginatedResponse.<ProductResponse>builder()
                .page(page)
                .size(size)
                .total(p.getTotalElements())
                .totalPages(p.getTotalPages())
                .data(p.getContent().stream().map(this::toProductResponse).toList())
                .build();
    }

    public ProductResponse getProduct(UUID id) {
        Product product = productRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Product not found: " + id));
        return toProductResponse(product);
    }

    @Transactional
    public ProductResponse createProduct(ProductDto dto) {
        Product product = Product.builder()
                .sku(dto.getSku())
                .name(dto.getName())
                .description(dto.getDescription())
                .unit(dto.getUnit() != null ? dto.getUnit() : "pcs")
                .quantity(dto.getQuantity())
                .build();
        return toProductResponse(productRepository.save(product));
    }

    @Transactional
    public ProductResponse updateProduct(UUID id, ProductDto dto) {
        Product product = productRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Product not found: " + id));
        product.setSku(dto.getSku());
        product.setName(dto.getName());
        product.setDescription(dto.getDescription());
        if (dto.getUnit() != null) {
            product.setUnit(dto.getUnit());
        }
        product.setQuantity(dto.getQuantity());
        return toProductResponse(productRepository.save(product));
    }

    @Transactional
    public void deleteProduct(UUID id) {
        if (!productRepository.existsById(id)) {
            throw new IllegalArgumentException("Product not found: " + id);
        }
        productRepository.deleteById(id);
    }

    @Transactional
    public List<ProductResponse> importProducts(List<ProductDto> products) {
        List<Product> entities = products.stream()
                .map(d -> Product.builder()
                        .sku(d.getSku())
                        .name(d.getName())
                        .description(d.getDescription())
                        .unit(d.getUnit() != null ? d.getUnit() : "pcs")
                        .quantity(d.getQuantity())
                        .build())
                .toList();
        return productRepository.saveAll(entities).stream().map(this::toProductResponse).toList();
    }


    public List<CartonResponse> getAllCartons(UUID layoutId) {
        List<Carton> cartons = layoutId == null
                ? cartonRepository.findAll()
                : cartonRepository.findByLayoutId(layoutId);
        return cartons.stream().map(this::toCartonResponse).toList();
    }

    public CartonResponse getCarton(UUID id) {
        Carton carton = cartonRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Carton not found: " + id));
        return toCartonResponse(carton);
    }

    public List<CartonResponse> getProductCartons(String sku) {
        return cartonRepository.findBySku(sku).stream().map(this::toCartonResponse).toList();
    }

    @Transactional
    public CartonResponse createCarton(CartonDto dto) {
        Layout layout = resolveLayout(dto.getLayoutId());
        Carton carton = Carton.builder()
                .sku(dto.getSku())
                .quantity(dto.getQuantity())
                .blockOrder(dto.getBlockOrder())
                .shelfOrder(dto.getShelfOrder())
                .cellOrder(dto.getCellOrder())
                .cellLevel(dto.getCellLevel())
                .coordinate(dto.getCoordinate())
                .layout(layout)
                .build();
        return toCartonResponse(cartonRepository.save(carton));
    }

    @Transactional
    public CartonResponse updateCarton(UUID id, CartonDto dto) {
        Carton carton = cartonRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Carton not found: " + id));
        carton.setSku(dto.getSku());
        carton.setQuantity(dto.getQuantity());
        carton.setBlockOrder(dto.getBlockOrder());
        carton.setShelfOrder(dto.getShelfOrder());
        carton.setCellOrder(dto.getCellOrder());
        carton.setCellLevel(dto.getCellLevel());
        carton.setCoordinate(dto.getCoordinate());
        carton.setLayout(resolveLayout(dto.getLayoutId()));
        return toCartonResponse(cartonRepository.save(carton));
    }

    @Transactional
    public void deleteCarton(UUID id) {
        if (!cartonRepository.existsById(id)) {
            throw new IllegalArgumentException("Carton not found: " + id);
        }
        cartonRepository.deleteById(id);
    }

    @Transactional
    public List<CartonResponse> importCartons(List<CartonDto> cartons) {
        List<Carton> entities = cartons.stream()
                .map(d -> {
                    Layout layout = resolveLayout(d.getLayoutId());
                    return Carton.builder()
                            .sku(d.getSku())
                            .quantity(d.getQuantity())
                            .blockOrder(d.getBlockOrder())
                            .shelfOrder(d.getShelfOrder())
                            .cellOrder(d.getCellOrder())
                            .cellLevel(d.getCellLevel())
                            .coordinate(d.getCoordinate())
                            .layout(layout)
                            .build();
                })
                .toList();
        return cartonRepository.saveAll(entities).stream().map(this::toCartonResponse).toList();
    }


    @Transactional
    public void clearInventory() {
        cartonRepository.deleteAll();
        productRepository.deleteAll();
    }


    private Layout resolveLayout(UUID layoutId) {
        if (layoutId != null) {
            return layoutRepository.findById(layoutId)
                    .orElseThrow(() -> new IllegalArgumentException("Layout not found: " + layoutId));
        }
        throw new IllegalArgumentException("layoutId is required");
    }

    private ProductResponse toProductResponse(Product p) {
        return ProductResponse.builder()
                .id(p.getId())
                .sku(p.getSku())
                .name(p.getName())
                .description(p.getDescription())
                .unit(p.getUnit())
                .quantity(p.getQuantity())
                .createdAt(p.getCreatedAt())
                .updatedAt(p.getUpdatedAt())
                .createdBy(p.getCreatedBy())
                .updatedBy(p.getUpdatedBy())
                .build();
    }

    private CartonResponse toCartonResponse(Carton c) {
        return CartonResponse.builder()
                .id(c.getId())
                .sku(c.getSku())
                .quantity(c.getQuantity())
                .blockOrder(c.getBlockOrder())
                .shelfOrder(c.getShelfOrder())
                .cellOrder(c.getCellOrder())
                .cellLevel(c.getCellLevel())
                .coordinate(c.getCoordinate())
                .layoutId(c.getLayout() != null ? c.getLayout().getId() : null)
                .createdAt(c.getCreatedAt())
                .updatedAt(c.getUpdatedAt())
                .createdBy(c.getCreatedBy())
                .updatedBy(c.getUpdatedBy())
                .build();
    }
}

package com.hmd.warehouseserver.order.service;

import com.hmd.warehouseserver.common.dto.PaginatedResponse;
import com.hmd.warehouseserver.inventory.dto.ProductResponse;
import com.hmd.warehouseserver.inventory.entity.Product;
import com.hmd.warehouseserver.inventory.repository.ProductRepository;
import com.hmd.warehouseserver.order.dto.OrderCreateRequest;
import com.hmd.warehouseserver.order.dto.OrderResponse;
import com.hmd.warehouseserver.order.dto.OrderUpdateRequest;
import com.hmd.warehouseserver.order.dto.OrderlineResponse;
import com.hmd.warehouseserver.order.entity.Order;
import com.hmd.warehouseserver.order.entity.OrderLine;
import com.hmd.warehouseserver.order.entity.OrderStatus;
import com.hmd.warehouseserver.warehouse.entity.Layout;
import com.hmd.warehouseserver.warehouse.repository.LayoutRepository;
import com.hmd.warehouseserver.wave.entity.Wave;
import com.hmd.warehouseserver.wave.repository.WaveRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.hmd.warehouseserver.order.repository.OrderRepository;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class OrderService {

    private final OrderRepository orderRepository;
    private final ProductRepository productRepository;
    private final WaveRepository waveRepository;
    private final LayoutRepository layoutRepository;

    @Transactional(readOnly = true)
    public PaginatedResponse<OrderResponse> getPaginatedOrders(int page, int size) {
        Page<Order> p = orderRepository.findAll(PageRequest.of(Math.max(0, page - 1), size));
        long total = orderRepository.count();
        int totalPages = size <= 0 ? 0 : (int) Math.ceil((double) total / size);

        Set<String> skus = p.getContent().stream()
                .flatMap(o -> o.getOrderLines().stream().map(OrderLine::getSku))
                .collect(Collectors.toSet());
        Map<String, Product> productMap = loadProductsBySku(skus);

        List<OrderResponse> data = p.getContent().stream()
                .map(o -> toOrderResponse(o, productMap))
                .toList();

        return PaginatedResponse.<OrderResponse>builder()
                .page(page)
                .size(size)
                .total(total)
                .totalPages(totalPages)
                .data(data)
                .build();
    }

    @Transactional(readOnly = true)
    public OrderResponse getOrder(UUID id) {
        Order order = orderRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Order not found: " + id));
        Map<String, Product> productMap = loadProductsBySku(
                order.getOrderLines().stream().map(OrderLine::getSku).collect(Collectors.toSet()));
        return toOrderResponse(order, productMap);
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> getOrdersByStatus(OrderStatus status) {
        List<Order> orders = orderRepository.findByStatus(status);
        Set<String> skus = orders.stream()
                .flatMap(o -> o.getOrderLines().stream().map(OrderLine::getSku))
                .collect(Collectors.toSet());
        Map<String, Product> productMap = loadProductsBySku(skus);
        return orders.stream().map(o -> toOrderResponse(o, productMap)).toList();
    }

    @Transactional
    public OrderResponse createOrder(OrderCreateRequest request) {
        Instant arrival = request.getArrivalTime() != null ? request.getArrivalTime() : Instant.now();
        String code = "ORD-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase();
        Layout layout = requireLayout(request.getLayoutId());

        Order order = Order.builder()
                .code(code)
                .arrivalTime(arrival)
                .status(OrderStatus.PENDING)
                .wave(null)
                .layout(layout)
                .build();

        if (request.getOrderlines() != null) {
            List<OrderLine> lines = request.getOrderlines().stream()
                    .map(l -> OrderLine.builder()
                            .order(order)
                            .sku(l.getSku())
                            .quantity(l.getQuantity())
                            .build())
                    .toList();
            order.getOrderLines().addAll(lines);
        }

        Order saved = orderRepository.save(order);
        Map<String, Product> productMap = loadProductsBySku(
                saved.getOrderLines().stream().map(OrderLine::getSku).collect(Collectors.toSet()));
        return toOrderResponse(saved, productMap);
    }

    @Transactional
    public OrderResponse updateOrder(UUID id, OrderUpdateRequest request) {
        Order order = orderRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Order not found: " + id));
        if (request.getArrivalTime() != null) {
            order.setArrivalTime(request.getArrivalTime());
        }
        if (request.getStatus() != null) {
            order.setStatus(request.getStatus());
        }
        if (request.getWaveId() != null) {
            Wave wave = waveRepository.findById(request.getWaveId())
                    .orElseThrow(() -> new IllegalArgumentException("Wave not found: " + request.getWaveId()));
            order.setWave(wave);
        }
        if (request.getOrderlines() != null) {
            order.getOrderLines().clear();
            List<OrderLine> newLines = request.getOrderlines().stream()
                    .map(l -> OrderLine.builder()
                            .order(order)
                            .sku(l.getSku())
                            .quantity(l.getQuantity())
                            .build())
                    .toList();
            order.getOrderLines().addAll(newLines);
        }
        Order saved = orderRepository.save(order);
        Map<String, Product> productMap = loadProductsBySku(
                saved.getOrderLines().stream().map(OrderLine::getSku).collect(Collectors.toSet()));
        return toOrderResponse(saved, productMap);
    }

    @Transactional
    public void deleteOrder(UUID id) {
        if (!orderRepository.existsById(id)) {
            throw new IllegalArgumentException("Order not found: " + id);
        }
        orderRepository.deleteById(id);
    }

    @Transactional
    public void clearOrders() {
        orderRepository.deleteAll();
    }

    @Transactional
    public List<OrderResponse> uploadOrders(List<OrderCreateRequest> orders) {
        List<Order> entities = new ArrayList<>();
        for (OrderCreateRequest req : orders) {
            Instant arrival = req.getArrivalTime() != null ? req.getArrivalTime() : Instant.now();
            String code = "ORD-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase();
            Layout layout = requireLayout(req.getLayoutId());

            Order order = Order.builder()
                    .code(code)
                    .arrivalTime(arrival)
                    .status(OrderStatus.PENDING)
                    .wave(null)
                    .layout(layout)
                    .build();

            if (req.getOrderlines() != null) {
                List<OrderLine> lines = req.getOrderlines().stream()
                        .map(l -> OrderLine.builder()
                                .order(order)
                                .sku(l.getSku())
                                .quantity(l.getQuantity())
                                .build())
                        .toList();
                order.getOrderLines().addAll(lines);
            }
            entities.add(order);
        }

        List<Order> saved = orderRepository.saveAll(entities);
        Set<String> skus = saved.stream()
                .flatMap(o -> o.getOrderLines().stream().map(OrderLine::getSku))
                .collect(Collectors.toSet());
        Map<String, Product> productMap = loadProductsBySku(skus);
        return saved.stream().map(o -> toOrderResponse(o, productMap)).toList();
    }

    // Called by VehicleService when all wave jobs complete
    @Transactional
    public void fulfillOrdersByWaveId(UUID waveId) {
        orderRepository.updateStatusByWaveId(waveId, OrderStatus.FULFILLED);
    }

    private Map<String, Product> loadProductsBySku(Set<String> skus) {
        if (skus.isEmpty()) {
            return Map.of();
        }
        return productRepository.findBySkuIn(skus).stream()
                .collect(Collectors.toMap(Product::getSku, p -> p, (a, b) -> a));
    }

    private OrderResponse toOrderResponse(Order o, Map<String, Product> productMap) {
        List<OrderlineResponse> lines = o.getOrderLines().stream()
                .map(ol -> {
                    Product p = productMap.get(ol.getSku());
                    return OrderlineResponse.builder()
                            .sku(ol.getSku())
                            .quantity(ol.getQuantity())
                            .product(p == null ? null : toProductResponse(p))
                            .build();
                })
                .toList();
        return OrderResponse.builder()
                .id(o.getId())
                .code(o.getCode())
                .arrivalTime(o.getArrivalTime())
                .status(o.getStatus())
                .layoutId(o.getLayout() != null ? o.getLayout().getId() : null)
                .waveId(o.getWave() != null ? o.getWave().getId() : null)
                .orderlines(lines)
                .createdAt(o.getCreatedAt())
                .updatedAt(o.getUpdatedAt())
                .createdBy(o.getCreatedBy())
                .updatedBy(o.getUpdatedBy())
                .build();
    }

    private ProductResponse toProductResponse(Product p) {
        return ProductResponse.builder()
                .id(p.getId())
                .sku(p.getSku())
                .name(p.getName())
                .quantity(p.getQuantity())
                .createdAt(p.getCreatedAt())
                .updatedAt(p.getUpdatedAt())
                .build();
    }

    private Layout requireLayout(UUID layoutId) {
        if (layoutId == null) {
            throw new IllegalArgumentException("layoutId is required");
        }
        return layoutRepository.findById(layoutId)
                .orElseThrow(() -> new IllegalArgumentException("Layout not found: " + layoutId));
    }
}

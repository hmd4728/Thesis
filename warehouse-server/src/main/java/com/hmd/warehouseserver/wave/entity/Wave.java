package com.hmd.warehouseserver.wave.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.hmd.warehouseserver.vehicle.entity.Vehicle;
import com.hmd.warehouseserver.warehouse.entity.Layout;
import jakarta.persistence.*;
import lombok.*;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedBy;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "waves")
@EntityListeners(AuditingEntityListener.class)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@ToString
public class Wave {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(length = 64, unique = true)
    private String code;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private WaveStatus status;

    @Column(name = "number_of_orders", nullable = false)
    private int numberOfOrders;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private WaveSource source = WaveSource.MANUAL;

    @Builder.Default
    @ManyToMany
    @JoinTable(
            name = "wave_vehicles",
            joinColumns = @JoinColumn(name = "wave_id"),
            inverseJoinColumns = @JoinColumn(name = "vehicle_id")
    )
    @ToString.Exclude
    private List<Vehicle> selectedVehicles = new ArrayList<>();

    @Builder.Default
    @Column(name = "estimated_picking_time", nullable = false)
    private double estimatedPickingTime = 0;

    @Builder.Default
    @Column(name = "avg_order_completion_time", nullable = false)
    private double avgOrderCompletionTime = 0;

    @Builder.Default
    @Column(name = "estimated_vehicles_stopping_time", nullable = false)
    private double estimatedVehiclesStoppingTime = 0;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "layout_id")
    @JsonIgnore
    private Layout layout;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @CreatedBy
    @Column(name = "created_by", nullable = false, updatable = false, length = 64)
    private String createdBy;

    @LastModifiedBy
    @Column(name = "updated_by", nullable = false, length = 64)
    private String updatedBy;

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Wave wave)) return false;
        return Objects.equals(id, wave.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}

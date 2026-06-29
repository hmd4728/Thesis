package com.hmd.warehouseserver.inventory.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.hmd.warehouseserver.common.entity.XyzCoordinate;
import com.hmd.warehouseserver.warehouse.entity.Layout;
import jakarta.persistence.*;
import lombok.*;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedBy;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "cartons",
        indexes = {
                @Index(name = "idx_cartons_sku", columnList = "sku"),
                @Index(name = "idx_cartons_loc", columnList = "block_order, shelf_order, cell_order, cell_level"),
                @Index(name = "idx_cartons_layout", columnList = "layout_id")
        })
@EntityListeners(AuditingEntityListener.class)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@ToString(exclude = "layout")
public class Carton {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private String sku;

    @Column(nullable = false)
    private int quantity;

    @Column(name = "block_order", nullable = false)
    private int blockOrder;

    @Column(name = "shelf_order", nullable = false)
    private int shelfOrder;

    @Column(name = "cell_order", nullable = false)
    private int cellOrder;

    @Column(name = "cell_level", nullable = false)
    private int cellLevel;

    @Embedded
    @AttributeOverrides({
            @AttributeOverride(name = "x", column = @Column(name = "coordinate_x")),
            @AttributeOverride(name = "y", column = @Column(name = "coordinate_y")),
            @AttributeOverride(name = "z", column = @Column(name = "coordinate_z"))
    })
    private XyzCoordinate coordinate;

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
    @Column(name = "created_by", length = 64, updatable = false)
    private String createdBy;

    @LastModifiedBy
    @Column(name = "updated_by", length = 64)
    private String updatedBy;

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Carton carton)) return false;
        return id != null && id.equals(carton.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}

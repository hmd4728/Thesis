package com.hmd.warehouseserver.warehouse.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedBy;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "layouts")
@EntityListeners(AuditingEntityListener.class)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@ToString(exclude = "blocks")
public class Layout {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "name", length = 128, nullable = false, unique = true)
    private String name;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb", nullable = false)
    private List<List<String>> matrix;

    @Embedded
    @AttributeOverrides({
            @AttributeOverride(name = "x", column = @Column(name = "vehicle_start_pos_x", nullable = false)),
            @AttributeOverride(name = "y", column = @Column(name = "vehicle_start_pos_y", nullable = false))
    })
    private XyCoordinate vehicleStartPos;

    @Embedded
    @AttributeOverrides({
            @AttributeOverride(name = "x", column = @Column(name = "vehicle_drop_pos_x", nullable = false)),
            @AttributeOverride(name = "y", column = @Column(name = "vehicle_drop_pos_y", nullable = false))
    })
    private XyCoordinate vehicleDropPos;

    @Column(name = "vehicle_area_width", nullable = false)
    private int vehicleAreaWidth;

    @Column(name = "vehicle_area_height", nullable = false)
    private int vehicleAreaHeight;

    @Builder.Default
    @Column(name = "vehicle_cell_moving_time", nullable = false)
    private double vehicleCellMovingTime = 0;

    @Builder.Default
    @Column(name = "vehicle_picking_time", nullable = false)
    private double vehiclePickingTime = 0;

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

    @OneToMany(mappedBy = "layout", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Block> blocks;

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Layout layout)) return false;
        return id != null && id.equals(layout.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}

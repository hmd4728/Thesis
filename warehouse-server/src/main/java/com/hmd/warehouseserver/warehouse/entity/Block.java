package com.hmd.warehouseserver.warehouse.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedBy;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(
        name = "blocks",
        indexes = {
                @Index(name = "idx_blocks_layout_order", columnList = "layout_id, block_order")
        },
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_blocks_layout_order", columnNames = {"layout_id", "block_order"})
        }
)
@EntityListeners(AuditingEntityListener.class)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@ToString(exclude = "layout")
public class Block {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "layout_id", nullable = false)
    @JsonIgnore
    private Layout layout;

    @Column(name = "root_x_coordinate", nullable = false)
    private int rootXCoordinate;

    @Column(name = "root_y_coordinate", nullable = false)
    private int rootYCoordinate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private BlockDirection direction;

    @Column(name = "number_of_shelf", nullable = false)
    private int numberOfShelf;

    @Column(name = "block_order", nullable = false)
    private int blockOrder;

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
        if (!(o instanceof Block block)) return false;
        return id != null && id.equals(block.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}

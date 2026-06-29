package com.hmd.warehouseserver.wave.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.hmd.warehouseserver.wave.entity.preview.AlgoDetail;
import com.hmd.warehouseserver.wave.entity.preview.WithoutCollisionHandlingData;
import jakarta.persistence.*;
import lombok.*;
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
@Table(name = "jobs_previews")
@EntityListeners(AuditingEntityListener.class)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@ToString(exclude = "wave")
public class JobsPreview {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "wave_id", nullable = false)
    @JsonIgnore
    private Wave wave;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "without_collision_handling_data", columnDefinition = "jsonb", nullable = false)
    private WithoutCollisionHandlingData withoutCollisionHandlingData;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "algo_details", columnDefinition = "jsonb")
    private List<AlgoDetail> algoDetails;

    @Builder.Default
    @Column(nullable = false)
    private boolean active = true;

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
        if (!(o instanceof JobsPreview that)) return false;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}

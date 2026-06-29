package com.hmd.warehouseserver.wave.repository;

import com.hmd.warehouseserver.wave.entity.JobsPreview;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface JobsPreviewRepository extends JpaRepository<JobsPreview, UUID> {

    Optional<JobsPreview> findFirstByActiveTrue();

    @Modifying
    @Query("UPDATE JobsPreview j SET j.active = false")
    int deactivateAll();

    @Modifying
    @Query("UPDATE JobsPreview j SET j.active = false WHERE j.wave.id = :waveId")
    int deactivateByWaveId(@Param("waveId") UUID waveId);

    @Query("SELECT jp FROM JobsPreview jp WHERE jp.wave.id = :waveId")
    List<JobsPreview> findByWaveId(@Param("waveId") UUID waveId);

    @Modifying
    @Query(value = """
            DELETE FROM jobs_previews jp
            USING waves w
            WHERE jp.wave_id = w.id
              AND w.layout_id = :layoutId
            """, nativeQuery = true)
    int deleteByWaveLayoutId(@Param("layoutId") UUID layoutId);
}

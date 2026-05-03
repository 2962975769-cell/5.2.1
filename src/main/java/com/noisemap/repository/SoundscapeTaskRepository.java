package com.noisemap.repository;

import com.noisemap.entity.SoundscapeTask;
import com.noisemap.entity.SoundscapeTask.TaskStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface SoundscapeTaskRepository extends JpaRepository<SoundscapeTask, Long> {
    
    List<SoundscapeTask> findByStatus(TaskStatus status);
    
    List<SoundscapeTask> findByStatusOrderByCreatedAtDesc(TaskStatus status);
    
    @Query("SELECT st FROM SoundscapeTask st WHERE st.status = :status AND " +
           "st.latitude BETWEEN :minLat AND :maxLat AND " +
           "st.longitude BETWEEN :minLng AND :maxLng")
    List<SoundscapeTask> findActiveTasksInBounds(
        @Param("status") TaskStatus status,
        @Param("minLat") Double minLat,
        @Param("maxLat") Double maxLat,
        @Param("minLng") Double minLng,
        @Param("maxLng") Double maxLng
    );
    
    @Query("SELECT st FROM SoundscapeTask st WHERE st.status = :status AND " +
           "st.latitude BETWEEN :lat - :radius/111000 AND :lat + :radius/111000 AND " +
           "st.longitude BETWEEN :lng - :radius/(111000 * COS(RADIANS(:lat))) AND :lng + :radius/(111000 * COS(RADIANS(:lat)))")
    List<SoundscapeTask> findActiveTasksNearby(
        @Param("status") TaskStatus status,
        @Param("lat") Double latitude,
        @Param("lng") Double longitude,
        @Param("radius") Double radiusInMeters
    );
    
    @Query("SELECT st FROM SoundscapeTask st WHERE st.status = :status AND st.endTime < :now")
    List<SoundscapeTask> findExpiredTasks(@Param("status") TaskStatus status, @Param("now") LocalDateTime now);
}

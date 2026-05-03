package com.noisemap.repository;

import com.noisemap.entity.NoiseReading;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface NoiseReadingRepository extends JpaRepository<NoiseReading, Long> {
    
    List<NoiseReading> findByUserId(Long userId);
    
    List<NoiseReading> findByCreatedAtBetween(LocalDateTime startTime, LocalDateTime endTime);
    
    @Query("SELECT nr FROM NoiseReading nr WHERE nr.latitude BETWEEN :minLat AND :maxLat AND nr.longitude BETWEEN :minLng AND :maxLng AND nr.createdAt >= :since")
    List<NoiseReading> findInBoundsSince(
        @Param("minLat") Double minLat,
        @Param("maxLat") Double maxLat,
        @Param("minLng") Double minLng,
        @Param("maxLng") Double maxLng,
        @Param("since") LocalDateTime since
    );
    
    @Query("SELECT nr FROM NoiseReading nr WHERE " +
           "nr.latitude BETWEEN :lat - :radius/111000 AND :lat + :radius/111000 AND " +
           "nr.longitude BETWEEN :lng - :radius/(111000 * COS(RADIANS(:lat))) AND :lng + :radius/(111000 * COS(RADIANS(:lat))) AND " +
           "nr.createdAt >= :since")
    List<NoiseReading> findNearbySince(
        @Param("lat") Double latitude,
        @Param("lng") Double longitude,
        @Param("radius") Double radiusInMeters,
        @Param("since") LocalDateTime since
    );
    
    @Query("SELECT nr FROM NoiseReading nr WHERE nr.userId = :userId AND nr.createdAt BETWEEN :startDate AND :endDate ORDER BY nr.createdAt")
    List<NoiseReading> findByUserIdAndDateRange(
        @Param("userId") Long userId,
        @Param("startDate") LocalDateTime startDate,
        @Param("endDate") LocalDateTime endDate
    );
}

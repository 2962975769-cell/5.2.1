package com.noisemap.repository;

import com.noisemap.entity.LocationInfo;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface LocationInfoRepository extends JpaRepository<LocationInfo, Long> {
    
    Optional<LocationInfo> findByLatitudeAndLongitude(Double latitude, Double longitude);
    
    List<LocationInfo> findByPlaceType(String placeType);
    
    @Query("SELECT li FROM LocationInfo li WHERE " +
           "li.latitude BETWEEN :minLat AND :maxLat AND " +
           "li.longitude BETWEEN :minLng AND :maxLng")
    List<LocationInfo> findInBounds(
        @Param("minLat") Double minLat,
        @Param("maxLat") Double maxLat,
        @Param("minLng") Double minLng,
        @Param("maxLng") Double maxLng
    );
    
    @Query("SELECT li FROM LocationInfo li WHERE " +
           "li.latitude BETWEEN :lat - :radius/111000 AND :lat + :radius/111000 AND " +
           "li.longitude BETWEEN :lng - :radius/(111000 * COS(RADIANS(:lat))) AND :lng + :radius/(111000 * COS(RADIANS(:lat)))")
    List<LocationInfo> findNearby(
        @Param("lat") Double latitude,
        @Param("lng") Double longitude,
        @Param("radius") Double radiusInMeters
    );
    
    List<LocationInfo> findByPlaceNameContainingIgnoreCase(String placeName);
}

package com.noisemap.repository;

import com.noisemap.entity.Theme;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ThemeRepository extends JpaRepository<Theme, Long> {
    
    Optional<Theme> findByName(String name);
    
    List<Theme> findByIsActiveTrue();
    
    Optional<Theme> findByIsDefaultTrue();
    
    List<Theme> findByRequiredPointsLessThanEqual(Integer points);
}

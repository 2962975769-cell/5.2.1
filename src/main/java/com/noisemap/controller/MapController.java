package com.noisemap.controller;

import com.noisemap.entity.LocationInfo;
import com.noisemap.repository.LocationInfoRepository;
import com.noisemap.service.MapService;
import com.noisemap.service.MapService.HeatmapPoint;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/map")
public class MapController {

    @Autowired
    private MapService mapService;

    @Autowired
    private LocationInfoRepository locationInfoRepository;

    @GetMapping("/heatmap")
    public ResponseEntity<List<HeatmapPoint>> getHeatmap(
            @RequestParam double minLat,
            @RequestParam double maxLat,
            @RequestParam double minLng,
            @RequestParam double maxLng,
            @RequestParam(defaultValue = "24") int hours,
            @RequestParam(defaultValue = "100") int gridSize) {
        
        List<HeatmapPoint> heatmapData = mapService.generateHeatmapData(
            minLat, maxLat, minLng, maxLng, hours, gridSize
        );
        
        return ResponseEntity.ok(heatmapData);
    }

    @GetMapping("/location/details")
    public ResponseEntity<Map<String, Object>> getLocationDetails(
            @RequestParam double lat,
            @RequestParam double lng,
            @RequestParam(defaultValue = "200") int radiusMeters) {
        
        Map<String, Object> details = mapService.getLocationNoiseDetails(lat, lng, radiusMeters);
        return ResponseEntity.ok(details);
    }

    @GetMapping("/places")
    public ResponseEntity<List<LocationInfo>> getPlacesInBounds(
            @RequestParam double minLat,
            @RequestParam double maxLat,
            @RequestParam double minLng,
            @RequestParam double maxLng) {
        
        List<LocationInfo> places = locationInfoRepository.findInBounds(minLat, maxLat, minLng, maxLng);
        return ResponseEntity.ok(places);
    }

    @GetMapping("/places/search")
    public ResponseEntity<List<LocationInfo>> searchPlaces(@RequestParam String query) {
        List<LocationInfo> places = locationInfoRepository.findByPlaceNameContainingIgnoreCase(query);
        return ResponseEntity.ok(places);
    }

    @GetMapping("/places/nearby")
    public ResponseEntity<List<LocationInfo>> getNearbyPlaces(
            @RequestParam double lat,
            @RequestParam double lng,
            @RequestParam(defaultValue = "1000") double radiusMeters) {
        
        List<LocationInfo> places = locationInfoRepository.findNearby(lat, lng, radiusMeters);
        return ResponseEntity.ok(places);
    }

    @GetMapping("/places/type")
    public ResponseEntity<List<LocationInfo>> getPlacesByType(@RequestParam String type) {
        List<LocationInfo> places = locationInfoRepository.findByPlaceType(type);
        return ResponseEntity.ok(places);
    }
}

package com.noisemap.controller;

import com.noisemap.entity.NoiseReading;
import com.noisemap.entity.User;
import com.noisemap.repository.NoiseReadingRepository;
import com.noisemap.repository.UserRepository;
import com.noisemap.security.JwtTokenUtil;
import com.noisemap.service.AudioProcessingService;
import com.noisemap.service.AudioProcessingService.NoiseLevel;
import com.noisemap.service.MapService;
import com.noisemap.service.MapService.HeatmapPoint;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/noise")
public class NoiseController {

    @Autowired
    private NoiseReadingRepository noiseReadingRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private AudioProcessingService audioProcessingService;

    @Autowired
    private JwtTokenUtil jwtTokenUtil;

    @Autowired
    private MapService mapService;

    @PostMapping("/submit")
    @Transactional
    public ResponseEntity<?> submitNoiseReading(
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @RequestBody NoiseReadingRequest request) {
        
        if (request.getLatitude() == null) {
            return ResponseEntity.badRequest().body(Map.of("message", "Latitude is required"));
        }
        
        if (request.getLongitude() == null) {
            return ResponseEntity.badRequest().body(Map.of("message", "Longitude is required"));
        }
        
        if (request.getLatitude() < -90 || request.getLatitude() > 90) {
            return ResponseEntity.badRequest().body(Map.of("message", "Latitude must be between -90 and 90"));
        }
        
        if (request.getLongitude() < -180 || request.getLongitude() > 180) {
            return ResponseEntity.badRequest().body(Map.of("message", "Longitude must be between -180 and 180"));
        }

        Long userId = null;
        boolean hasValidToken = false;
        
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            String token = authHeader.substring(7);
            try {
                if (!jwtTokenUtil.isTokenExpired(token)) {
                    userId = jwtTokenUtil.extractUserId(token);
                    hasValidToken = true;
                }
            } catch (Exception e) {
            }
        }

        double decibelValue;
        
        if (request.getDecibelValue() != null) {
            decibelValue = request.getDecibelValue();
            if (decibelValue < 0) {
                return ResponseEntity.badRequest().body(Map.of("message", "Decibel value cannot be negative"));
            }
        } else if (request.getAudioSamples() != null && request.getAudioSamples().length > 0) {
            decibelValue = audioProcessingService.calculateDecibels(request.getAudioSamples());
        } else {
            return ResponseEntity.badRequest().body(Map.of("message", "No noise data provided"));
        }

        NoiseReading reading = new NoiseReading();
        reading.setUserId(userId);
        reading.setLatitude(request.getLatitude());
        reading.setLongitude(request.getLongitude());
        reading.setDecibelValue(decibelValue);
        reading.setAccuracy(request.getAccuracy());
        
        NoiseLevel noiseLevel = audioProcessingService.getNoiseLevel(decibelValue);
        reading.setNoiseLevel(noiseLevel.getDescription());

        noiseReadingRepository.save(reading);

        if (hasValidToken && userId != null) {
            User user = userRepository.findById(userId).orElse(null);
            if (user != null) {
                user.incrementTotalReadings();
                userRepository.save(user);
            }
        }

        Map<String, Object> response = new HashMap<>();
        response.put("success", true);
        response.put("readingId", reading.getId());
        response.put("decibelValue", decibelValue);
        response.put("noiseLevel", noiseLevel.getDescription());
        response.put("noiseLevelRange", noiseLevel.getRange());
        response.put("color", noiseLevel.getColor());
        response.put("intensity", noiseLevel.getIntensity());
        response.put("timestamp", reading.getCreatedAt());
        response.put("isAnonymous", userId == null);

        return ResponseEntity.ok(response);
    }

    @GetMapping("/my-readings")
    public ResponseEntity<?> getMyReadings(
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @RequestParam(defaultValue = "24") int hours) {
        
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(Map.of("message", "Authorization header is missing or invalid"));
        }
        
        String token = authHeader.substring(7);
        
        try {
            if (jwtTokenUtil.isTokenExpired(token)) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("message", "Token has expired"));
            }
            
            String tokenType = jwtTokenUtil.extractTokenType(token);
            if (!"access".equals(tokenType)) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("message", "Invalid token type. Access token required."));
            }
            
            Long userId = jwtTokenUtil.extractUserId(token);
            
            if (userId == null) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("message", "Invalid token: user ID not found"));
            }
            
            LocalDateTime since = LocalDateTime.now().minusHours(hours);
            List<NoiseReading> readings = noiseReadingRepository.findByUserIdAndDateRange(
                userId, since, LocalDateTime.now()
            );
            
            return ResponseEntity.ok(readings);
            
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(Map.of("message", "Invalid or malformed token"));
        }
    }

    @GetMapping("/stats")
    public ResponseEntity<Map<String, Object>> getNoiseStats(
            @RequestParam(required = false) Double lat,
            @RequestParam(required = false) Double lng,
            @RequestParam(defaultValue = "500") double radiusMeters,
            @RequestParam(defaultValue = "24") int hours,
            @RequestParam(required = false) Double minLat,
            @RequestParam(required = false) Double maxLat,
            @RequestParam(required = false) Double minLng,
            @RequestParam(required = false) Double maxLng,
            @RequestParam(defaultValue = "false") boolean includeHeatmap) {
        
        Map<String, Object> result = new HashMap<>();
        
        if (lat != null && lng != null) {
            LocalDateTime since = LocalDateTime.now().minusHours(hours);
            List<NoiseReading> readings = noiseReadingRepository.findNearbySince(
                lat, lng, radiusMeters, since
            );

            if (readings.isEmpty()) {
                result.put("hasData", false);
            } else {
                double[] decibelValues = readings.stream()
                    .mapToDouble(NoiseReading::getDecibelValue)
                    .toArray();

                double avgDecibel = audioProcessingService.calculateAverageDecibels(decibelValues);
                double minDecibel = readings.stream().mapToDouble(NoiseReading::getDecibelValue).min().orElse(0);
                double maxDecibel = readings.stream().mapToDouble(NoiseReading::getDecibelValue).max().orElse(0);

                NoiseLevel avgNoiseLevel = audioProcessingService.getNoiseLevel(avgDecibel);

                result.put("hasData", true);
                result.put("averageDecibel", Math.round(avgDecibel * 10.0) / 10.0);
                result.put("minDecibel", Math.round(minDecibel * 10.0) / 10.0);
                result.put("maxDecibel", Math.round(maxDecibel * 10.0) / 10.0);
                result.put("noiseLevel", avgNoiseLevel.getDescription());
                result.put("noiseLevelRange", avgNoiseLevel.getRange());
                result.put("color", avgNoiseLevel.getColor());
                result.put("intensity", avgNoiseLevel.getIntensity());
                result.put("readingCount", readings.size());
            }
        } else {
            result.put("hasData", false);
            result.put("message", "Location parameters (lat, lng) not provided");
        }
        
        if (includeHeatmap && minLat != null && maxLat != null && minLng != null && maxLng != null) {
            try {
                List<HeatmapPoint> heatmap = mapService.getSimplifiedHeatmap(minLat, maxLat, minLng, maxLng, hours);
                result.put("heatmap", heatmap);
            } catch (Exception e) {
                result.put("heatmapError", "Failed to generate heatmap: " + e.getMessage());
            }
        }

        return ResponseEntity.ok(result);
    }

    @GetMapping("/heatmap")
    public ResponseEntity<?> getHeatmap(
            @RequestParam double minLat,
            @RequestParam double maxLat,
            @RequestParam double minLng,
            @RequestParam double maxLng,
            @RequestParam(defaultValue = "24") int hours,
            @RequestParam(defaultValue = "50") int gridSize) {
        
        if (minLat >= maxLat) {
            return ResponseEntity.badRequest().body(Map.of("message", "minLat must be less than maxLat"));
        }
        
        if (minLng >= maxLng) {
            return ResponseEntity.badRequest().body(Map.of("message", "minLng must be less than maxLng"));
        }
        
        if (gridSize < 5 || gridSize > 200) {
            return ResponseEntity.badRequest().body(Map.of("message", "gridSize must be between 5 and 200"));
        }
        
        try {
            List<HeatmapPoint> heatmap = mapService.generateHeatmapData(
                minLat, maxLat, minLng, maxLng, hours, gridSize
            );
            
            Map<String, Object> result = new HashMap<>();
            result.put("heatmapPoints", heatmap);
            result.put("count", heatmap.size());
            result.put("hours", hours);
            result.put("gridSize", gridSize);
            
            return ResponseEntity.ok(result);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(Map.of("message", "Failed to generate heatmap: " + e.getMessage()));
        }
    }

    @GetMapping("/noise-levels")
    public ResponseEntity<List<Map<String, Object>>> getNoiseLevelDefinitions() {
        List<Map<String, Object>> levels = List.of(
            Map.of(
                "level", NoiseLevel.QUIET.name(),
                "description", NoiseLevel.QUIET.getDescription(),
                "range", NoiseLevel.QUIET.getRange(),
                "color", NoiseLevel.QUIET.getColor(),
                "intensity", NoiseLevel.QUIET.getIntensity()
            ),
            Map.of(
                "level", NoiseLevel.MODERATE.name(),
                "description", NoiseLevel.MODERATE.getDescription(),
                "range", NoiseLevel.MODERATE.getRange(),
                "color", NoiseLevel.MODERATE.getColor(),
                "intensity", NoiseLevel.MODERATE.getIntensity()
            ),
            Map.of(
                "level", NoiseLevel.LOUD.name(),
                "description", NoiseLevel.LOUD.getDescription(),
                "range", NoiseLevel.LOUD.getRange(),
                "color", NoiseLevel.LOUD.getColor(),
                "intensity", NoiseLevel.LOUD.getIntensity()
            ),
            Map.of(
                "level", NoiseLevel.VERY_LOUD.name(),
                "description", NoiseLevel.VERY_LOUD.getDescription(),
                "range", NoiseLevel.VERY_LOUD.getRange(),
                "color", NoiseLevel.VERY_LOUD.getColor(),
                "intensity", NoiseLevel.VERY_LOUD.getIntensity()
            )
        );
        
        return ResponseEntity.ok(levels);
    }

    public static class NoiseReadingRequest {
        private Double latitude;
        private Double longitude;
        private Double decibelValue;
        private Float accuracy;
        private short[] audioSamples;

        public Double getLatitude() {
            return latitude;
        }

        public void setLatitude(Double latitude) {
            this.latitude = latitude;
        }

        public Double getLongitude() {
            return longitude;
        }

        public void setLongitude(Double longitude) {
            this.longitude = longitude;
        }

        public Double getDecibelValue() {
            return decibelValue;
        }

        public void setDecibelValue(Double decibelValue) {
            this.decibelValue = decibelValue;
        }

        public Float getAccuracy() {
            return accuracy;
        }

        public void setAccuracy(Float accuracy) {
            this.accuracy = accuracy;
        }

        public short[] getAudioSamples() {
            return audioSamples;
        }

        public void setAudioSamples(short[] audioSamples) {
            this.audioSamples = audioSamples;
        }
    }
}

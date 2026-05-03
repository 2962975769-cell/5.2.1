package com.noisemap.controller;

import com.noisemap.entity.NoiseReading;
import com.noisemap.entity.User;
import com.noisemap.repository.NoiseReadingRepository;
import com.noisemap.repository.UserRepository;
import com.noisemap.security.JwtTokenUtil;
import com.noisemap.service.AudioProcessingService;
import com.noisemap.service.AudioProcessingService.NoiseLevel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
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

    @PostMapping("/submit")
    public ResponseEntity<?> submitNoiseReading(
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @RequestBody NoiseReadingRequest request) {
        
        Long userId = null;
        
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            String token = authHeader.substring(7);
            try {
                userId = jwtTokenUtil.extractUserId(token);
            } catch (Exception e) {
            }
        }

        double decibelValue;
        
        if (request.getDecibelValue() != null) {
            decibelValue = request.getDecibelValue();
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

        if (userId != null) {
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
        response.put("timestamp", reading.getCreatedAt());

        return ResponseEntity.ok(response);
    }

    @GetMapping("/my-readings")
    public ResponseEntity<List<NoiseReading>> getMyReadings(
            @RequestHeader("Authorization") String authHeader,
            @RequestParam(defaultValue = "24") int hours) {
        
        String token = authHeader.substring(7);
        Long userId = jwtTokenUtil.extractUserId(token);
        
        LocalDateTime since = LocalDateTime.now().minusHours(hours);
        List<NoiseReading> readings = noiseReadingRepository.findByUserIdAndDateRange(
            userId, since, LocalDateTime.now()
        );
        
        return ResponseEntity.ok(readings);
    }

    @GetMapping("/stats")
    public ResponseEntity<Map<String, Object>> getNoiseStats(
            @RequestParam double lat,
            @RequestParam double lng,
            @RequestParam(defaultValue = "500") double radiusMeters,
            @RequestParam(defaultValue = "24") int hours) {
        
        LocalDateTime since = LocalDateTime.now().minusHours(hours);
        List<NoiseReading> readings = noiseReadingRepository.findNearbySince(
            lat, lng, radiusMeters, since
        );

        Map<String, Object> stats = new HashMap<>();
        
        if (readings.isEmpty()) {
            stats.put("hasData", false);
            return ResponseEntity.ok(stats);
        }

        double[] decibelValues = readings.stream()
            .mapToDouble(NoiseReading::getDecibelValue)
            .toArray();

        double avgDecibel = audioProcessingService.calculateAverageDecibels(decibelValues);
        double minDecibel = readings.stream().mapToDouble(NoiseReading::getDecibelValue).min().orElse(0);
        double maxDecibel = readings.stream().mapToDouble(NoiseReading::getDecibelValue).max().orElse(0);

        NoiseLevel avgNoiseLevel = audioProcessingService.getNoiseLevel(avgDecibel);

        stats.put("hasData", true);
        stats.put("averageDecibel", Math.round(avgDecibel * 10.0) / 10.0);
        stats.put("minDecibel", Math.round(minDecibel * 10.0) / 10.0);
        stats.put("maxDecibel", Math.round(maxDecibel * 10.0) / 10.0);
        stats.put("noiseLevel", avgNoiseLevel.getDescription());
        stats.put("noiseLevelRange", avgNoiseLevel.getRange());
        stats.put("color", avgNoiseLevel.getColor());
        stats.put("readingCount", readings.size());

        return ResponseEntity.ok(stats);
    }

    @GetMapping("/noise-levels")
    public ResponseEntity<List<Map<String, Object>>> getNoiseLevelDefinitions() {
        List<Map<String, Object>> levels = List.of(
            Map.of(
                "level", NoiseLevel.QUIET.name(),
                "description", NoiseLevel.QUIET.getDescription(),
                "range", NoiseLevel.QUIET.getRange(),
                "color", NoiseLevel.QUIET.getColor()
            ),
            Map.of(
                "level", NoiseLevel.MODERATE.name(),
                "description", NoiseLevel.MODERATE.getDescription(),
                "range", NoiseLevel.MODERATE.getRange(),
                "color", NoiseLevel.MODERATE.getColor()
            ),
            Map.of(
                "level", NoiseLevel.LOUD.name(),
                "description", NoiseLevel.LOUD.getDescription(),
                "range", NoiseLevel.LOUD.getRange(),
                "color", NoiseLevel.LOUD.getColor()
            ),
            Map.of(
                "level", NoiseLevel.VERY_LOUD.name(),
                "description", NoiseLevel.VERY_LOUD.getDescription(),
                "range", NoiseLevel.VERY_LOUD.getRange(),
                "color", NoiseLevel.VERY_LOUD.getColor()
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

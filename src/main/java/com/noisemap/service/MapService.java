package com.noisemap.service;

import com.noisemap.entity.NoiseReading;
import com.noisemap.repository.NoiseReadingRepository;
import com.noisemap.service.AudioProcessingService.NoiseLevel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class MapService {

    @Autowired
    private NoiseReadingRepository noiseReadingRepository;

    private static final int DEFAULT_GRID_SIZE = 100; 
    private static final double IDW_POWER = 2.0; 
    private static final int MAX_SEARCH_POINTS = 50; 

    public List<HeatmapPoint> generateHeatmapData(double minLat, double maxLat, 
                                                    double minLng, double maxLng, 
                                                    int hours, int gridSize) {
        
        LocalDateTime since = LocalDateTime.now().minusHours(hours);
        
        List<NoiseReading> readings = noiseReadingRepository.findInBoundsSince(
            minLat, maxLat, minLng, maxLng, since
        );
        
        if (readings.isEmpty()) {
            return new ArrayList<>();
        }
        
        return generateGridHeatmap(readings, minLat, maxLat, minLng, maxLng, gridSize);
    }

    public List<HeatmapPoint> generateHeatmapData(double minLat, double maxLat, 
                                                    double minLng, double maxLng, int hours) {
        return generateHeatmapData(minLat, maxLat, minLng, maxLng, hours, DEFAULT_GRID_SIZE);
    }

    private List<HeatmapPoint> generateGridHeatmap(List<NoiseReading> readings, 
                                                     double minLat, double maxLat, 
                                                     double minLng, double maxLng, 
                                                     int gridSize) {
        
        double latStep = (maxLat - minLat) / gridSize;
        double lngStep = (maxLng - minLng) / gridSize;
        
        Map<String, List<NoiseReading>> gridCells = new HashMap<>();
        
        for (NoiseReading reading : readings) {
            int latIndex = (int) Math.floor((reading.getLatitude() - minLat) / latStep);
            int lngIndex = (int) Math.floor((reading.getLongitude() - minLng) / lngStep);
            
            if (latIndex >= 0 && latIndex < gridSize && lngIndex >= 0 && lngIndex < gridSize) {
                String key = latIndex + "," + lngIndex;
                gridCells.computeIfAbsent(key, k -> new ArrayList<>()).add(reading);
            }
        }
        
        List<HeatmapPoint> heatmapPoints = new ArrayList<>();
        
        for (int i = 0; i < gridSize; i++) {
            for (int j = 0; j < gridSize; j++) {
                String key = i + "," + j;
                List<NoiseReading> cellReadings = gridCells.get(key);
                
                double cellLat = minLat + (i + 0.5) * latStep;
                double cellLng = minLng + (j + 0.5) * lngStep;
                
                double avgDecibel;
                
                if (cellReadings != null && !cellReadings.isEmpty()) {
                    avgDecibel = calculateAverageDecibel(cellReadings);
                } else {
                    avgDecibel = interpolateDecibel(cellLat, cellLng, readings);
                }
                
                if (avgDecibel > 0) {
                    HeatmapPoint point = new HeatmapPoint(
                        cellLat, cellLng, avgDecibel, 
                        getHeatmapIntensity(avgDecibel),
                        getHeatmapColor(avgDecibel)
                    );
                    heatmapPoints.add(point);
                }
            }
        }
        
        return heatmapPoints;
    }

    private double calculateAverageDecibel(List<NoiseReading> readings) {
        if (readings == null || readings.isEmpty()) {
            return 0.0;
        }
        
        double sumPower = 0.0;
        for (NoiseReading reading : readings) {
            sumPower += Math.pow(10, reading.getDecibelValue() / 10);
        }
        
        double averagePower = sumPower / readings.size();
        return 10 * Math.log10(averagePower);
    }

    private double interpolateDecibel(double lat, double lng, List<NoiseReading> readings) {
        if (readings == null || readings.isEmpty()) {
            return 0.0;
        }
        
        List<DistanceReading> distanceReadings = new ArrayList<>();
        
        for (NoiseReading reading : readings) {
            double distance = calculateDistance(lat, lng, reading.getLatitude(), reading.getLongitude());
            
            if (distance < 5000) { 
                distanceReadings.add(new DistanceReading(distance, reading.getDecibelValue()));
            }
        }
        
        if (distanceReadings.isEmpty()) {
            return 0.0;
        }
        
        Collections.sort(distanceReadings);
        
        List<DistanceReading> nearestReadings = distanceReadings.stream()
            .limit(MAX_SEARCH_POINTS)
            .collect(Collectors.toList());
        
        return inverseDistanceWeighting(nearestReadings);
    }

    private double inverseDistanceWeighting(List<DistanceReading> readings) {
        if (readings == null || readings.isEmpty()) {
            return 0.0;
        }
        
        double numerator = 0.0;
        double denominator = 0.0;
        
        for (DistanceReading reading : readings) {
            double distance = reading.getDistance();
            
            if (distance < 0.1) { 
                return reading.getDecibelValue();
            }
            
            double weight = 1.0 / Math.pow(distance, IDW_POWER);
            numerator += reading.getDecibelValue() * weight;
            denominator += weight;
        }
        
        if (denominator == 0) {
            return 0.0;
        }
        
        return numerator / denominator;
    }

    private double calculateDistance(double lat1, double lng1, double lat2, double lng2) {
        double earthRadius = 6371000; 
        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);
        
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2) +
                   Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) *
                   Math.sin(dLng / 2) * Math.sin(dLng / 2);
        
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        
        return earthRadius * c;
    }

    private double getHeatmapIntensity(double decibel) {
        if (decibel <= 40) {
            return 0.2;
        } else if (decibel <= 55) {
            return 0.4;
        } else if (decibel <= 70) {
            return 0.7;
        } else {
            return 1.0;
        }
    }

    private String getHeatmapColor(double decibel) {
        if (decibel <= 40) {
            return NoiseLevel.QUIET.getColor();
        } else if (decibel <= 55) {
            return NoiseLevel.MODERATE.getColor();
        } else if (decibel <= 70) {
            return NoiseLevel.LOUD.getColor();
        } else {
            return NoiseLevel.VERY_LOUD.getColor();
        }
    }

    public Map<String, Object> getLocationNoiseDetails(double lat, double lng, int radiusMeters) {
        LocalDateTime since = LocalDateTime.now().minusHours(24);
        
        List<NoiseReading> readings = noiseReadingRepository.findNearbySince(
            lat, lng, (double) radiusMeters, since
        );
        
        Map<String, Object> result = new HashMap<>();
        
        if (readings.isEmpty()) {
            result.put("hasData", false);
            return result;
        }
        
        double avgDecibel = calculateAverageDecibel(readings);
        
        Map<Integer, List<Double>> hourlyData = new TreeMap<>();
        for (NoiseReading reading : readings) {
            int hour = reading.getCreatedAt().getHour();
            hourlyData.computeIfAbsent(hour, k -> new ArrayList<>()).add(reading.getDecibelValue());
        }
        
        List<Map<String, Object>> hourlyCurve = new ArrayList<>();
        for (Map.Entry<Integer, List<Double>> entry : hourlyData.entrySet()) {
            double hourAvg = calculateAverageFromList(entry.getValue());
            Map<String, Object> hourData = new HashMap<>();
            hourData.put("hour", entry.getKey());
            hourData.put("decibel", Math.round(hourAvg * 10.0) / 10.0);
            hourData.put("count", entry.getValue().size());
            hourlyCurve.add(hourData);
        }
        
        result.put("hasData", true);
        result.put("averageDecibel", Math.round(avgDecibel * 10.0) / 10.0);
        result.put("noiseLevel", getNoiseLevelDescription(avgDecibel));
        result.put("readingCount", readings.size());
        result.put("hourlyCurve", hourlyCurve);
        result.put("minDecibel", readings.stream().mapToDouble(NoiseReading::getDecibelValue).min().orElse(0.0));
        result.put("maxDecibel", readings.stream().mapToDouble(NoiseReading::getDecibelValue).max().orElse(0.0));
        
        return result;
    }

    private double calculateAverageFromList(List<Double> values) {
        if (values == null || values.isEmpty()) {
            return 0.0;
        }
        
        double sumPower = 0.0;
        for (double value : values) {
            sumPower += Math.pow(10, value / 10);
        }
        
        double averagePower = sumPower / values.size();
        return 10 * Math.log10(averagePower);
    }

    private String getNoiseLevelDescription(double decibel) {
        if (decibel <= 40) {
            return NoiseLevel.QUIET.getDescription();
        } else if (decibel <= 55) {
            return NoiseLevel.MODERATE.getDescription();
        } else if (decibel <= 70) {
            return NoiseLevel.LOUD.getDescription();
        } else {
            return NoiseLevel.VERY_LOUD.getDescription();
        }
    }

    public static class HeatmapPoint {
        private double latitude;
        private double longitude;
        private double decibelValue;
        private double intensity;
        private String color;

        public HeatmapPoint(double latitude, double longitude, double decibelValue, 
                            double intensity, String color) {
            this.latitude = latitude;
            this.longitude = longitude;
            this.decibelValue = decibelValue;
            this.intensity = intensity;
            this.color = color;
        }

        public double getLatitude() {
            return latitude;
        }

        public double getLongitude() {
            return longitude;
        }

        public double getDecibelValue() {
            return decibelValue;
        }

        public double getIntensity() {
            return intensity;
        }

        public String getColor() {
            return color;
        }
    }

    private static class DistanceReading implements Comparable<DistanceReading> {
        private double distance;
        private double decibelValue;

        public DistanceReading(double distance, double decibelValue) {
            this.distance = distance;
            this.decibelValue = decibelValue;
        }

        public double getDistance() {
            return distance;
        }

        public double getDecibelValue() {
            return decibelValue;
        }

        @Override
        public int compareTo(DistanceReading other) {
            return Double.compare(this.distance, other.distance);
        }
    }
}

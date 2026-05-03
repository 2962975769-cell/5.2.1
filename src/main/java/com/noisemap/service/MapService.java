package com.noisemap.service;

import com.noisemap.entity.NoiseReading;
import com.noisemap.repository.NoiseReadingRepository;
import com.noisemap.service.AudioProcessingService.NoiseLevel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;

@Service
public class MapService {

    @Autowired
    private NoiseReadingRepository noiseReadingRepository;

    @Value("${map.interpolation.radius-meters:5000}")
    private double interpolationRadiusMeters;

    @Value("${map.interpolation.idw-power:2.0}")
    private double idwPower;

    @Value("${map.interpolation.max-search-points:50}")
    private int maxSearchPoints;

    @Value("${map.default-grid-size:100}")
    private int defaultGridSize;

    private static final double GRID_CELL_SIZE_METERS = 500.0;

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
        
        SpatialIndex spatialIndex = new SpatialIndex(readings, minLat, maxLat, minLng, maxLng);
        
        return generateGridHeatmap(spatialIndex, minLat, maxLat, minLng, maxLng, gridSize);
    }

    public List<HeatmapPoint> generateHeatmapData(double minLat, double maxLat, 
                                                    double minLng, double maxLng, int hours) {
        return generateHeatmapData(minLat, maxLat, minLng, maxLng, hours, defaultGridSize);
    }

    private List<HeatmapPoint> generateGridHeatmap(SpatialIndex spatialIndex, 
                                                     double minLat, double maxLat, 
                                                     double minLng, double maxLng, 
                                                     int gridSize) {
        
        double latStep = (maxLat - minLat) / gridSize;
        double lngStep = (maxLng - minLng) / gridSize;
        
        List<HeatmapPoint> heatmapPoints = new ArrayList<>();
        
        for (int i = 0; i < gridSize; i++) {
            for (int j = 0; j < gridSize; j++) {
                double cellLat = minLat + (i + 0.5) * latStep;
                double cellLng = minLng + (j + 0.5) * lngStep;
                
                List<NoiseReading> cellReadings = spatialIndex.getReadingsInCell(i, j, gridSize, minLat, minLng, latStep, lngStep);
                
                double avgDecibel;
                
                if (cellReadings != null && !cellReadings.isEmpty()) {
                    avgDecibel = calculateAverageDecibel(cellReadings);
                } else {
                    List<DistanceReading> nearbyReadings = spatialIndex.findNearbyReadings(
                        cellLat, cellLng, interpolationRadiusMeters, maxSearchPoints
                    );
                    avgDecibel = inverseDistanceWeighting(nearbyReadings);
                }
                
                if (avgDecibel > 0) {
                    NoiseLevel noiseLevel = getNoiseLevel(avgDecibel);
                    HeatmapPoint point = new HeatmapPoint(
                        cellLat, cellLng, avgDecibel, 
                        noiseLevel.getIntensity(),
                        noiseLevel.getColor()
                    );
                    heatmapPoints.add(point);
                }
            }
        }
        
        return heatmapPoints;
    }

    private NoiseLevel getNoiseLevel(double decibels) {
        if (decibels <= 40) {
            return NoiseLevel.QUIET;
        } else if (decibels <= 55) {
            return NoiseLevel.MODERATE;
        } else if (decibels <= 70) {
            return NoiseLevel.LOUD;
        } else {
            return NoiseLevel.VERY_LOUD;
        }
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
            
            double weight = 1.0 / Math.pow(distance, idwPower);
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
        NoiseLevel noiseLevel = getNoiseLevel(avgDecibel);
        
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
        result.put("noiseLevel", noiseLevel.getDescription());
        result.put("noiseLevelRange", noiseLevel.getRange());
        result.put("color", noiseLevel.getColor());
        result.put("intensity", noiseLevel.getIntensity());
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

    public List<HeatmapPoint> getSimplifiedHeatmap(double minLat, double maxLat, 
                                                      double minLng, double maxLng, int hours) {
        return generateHeatmapData(minLat, maxLat, minLng, maxLng, hours, 20);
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
        private final double distance;
        private final double decibelValue;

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

    private class SpatialIndex {
        private final Map<String, List<NoiseReading>> gridCells;
        private final double latPerCell;
        private final double lngPerCell;
        private final double baseLat;
        private final double baseLng;
        private final int gridSize;

        public SpatialIndex(List<NoiseReading> readings, double minLat, double maxLat, 
                            double minLng, double maxLng) {
            this.baseLat = minLat;
            this.baseLng = minLng;
            
            double latRange = maxLat - minLat;
            double lngRange = maxLng - minLng;
            
            double latPerMeter = 1.0 / 111000.0;
            this.latPerCell = GRID_CELL_SIZE_METERS * latPerMeter;
            
            double avgLat = (minLat + maxLat) / 2;
            double lngPerMeter = 1.0 / (111000.0 * Math.cos(Math.toRadians(avgLat)));
            this.lngPerCell = GRID_CELL_SIZE_METERS * lngPerMeter;
            
            this.gridSize = Math.max(
                (int) Math.ceil(latRange / latPerCell),
                (int) Math.ceil(lngRange / lngPerCell)
            );
            
            this.gridCells = new HashMap<>();
            buildIndex(readings);
        }

        private void buildIndex(List<NoiseReading> readings) {
            for (NoiseReading reading : readings) {
                int cellX = (int) Math.floor((reading.getLatitude() - baseLat) / latPerCell);
                int cellY = (int) Math.floor((reading.getLongitude() - baseLng) / lngPerCell);
                
                String key = cellX + "," + cellY;
                gridCells.computeIfAbsent(key, k -> new ArrayList<>()).add(reading);
            }
        }

        public List<NoiseReading> getReadingsInCell(int i, int j, int targetGridSize, 
                                                       double minLat, double minLng, 
                                                       double latStep, double lngStep) {
            double cellCenterLat = minLat + (i + 0.5) * latStep;
            double cellCenterLng = minLng + (j + 0.5) * lngStep;
            
            int cellX = (int) Math.floor((cellCenterLat - baseLat) / latPerCell);
            int cellY = (int) Math.floor((cellCenterLng - baseLng) / lngPerCell);
            
            List<NoiseReading> result = new ArrayList<>();
            
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    String key = (cellX + dx) + "," + (cellY + dy);
                    List<NoiseReading> cellReadings = gridCells.get(key);
                    if (cellReadings != null) {
                        result.addAll(cellReadings);
                    }
                }
            }
            
            return result;
        }

        public List<DistanceReading> findNearbyReadings(double lat, double lng, 
                                                          double radiusMeters, int maxResults) {
            List<DistanceReading> result = new ArrayList<>();
            
            int centerCellX = (int) Math.floor((lat - baseLat) / latPerCell);
            int centerCellY = (int) Math.floor((lng - baseLng) / lngPerCell);
            
            int cellsToSearch = (int) Math.ceil(radiusMeters / GRID_CELL_SIZE_METERS) + 1;
            
            for (int dx = -cellsToSearch; dx <= cellsToSearch; dx++) {
                for (int dy = -cellsToSearch; dy <= cellsToSearch; dy++) {
                    String key = (centerCellX + dx) + "," + (centerCellY + dy);
                    List<NoiseReading> cellReadings = gridCells.get(key);
                    
                    if (cellReadings != null) {
                        for (NoiseReading reading : cellReadings) {
                            double distance = calculateDistance(lat, lng, reading.getLatitude(), reading.getLongitude());
                            if (distance <= radiusMeters) {
                                result.add(new DistanceReading(distance, reading.getDecibelValue()));
                            }
                        }
                    }
                }
            }
            
            Collections.sort(result);
            
            if (result.size() > maxResults) {
                return result.subList(0, maxResults);
            }
            
            return result;
        }
    }

    public double getInterpolationRadiusMeters() {
        return interpolationRadiusMeters;
    }

    public double getIdwPower() {
        return idwPower;
    }

    public int getMaxSearchPoints() {
        return maxSearchPoints;
    }

    public int getDefaultGridSize() {
        return defaultGridSize;
    }
}

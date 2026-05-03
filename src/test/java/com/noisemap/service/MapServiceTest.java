package com.noisemap.service;

import com.noisemap.entity.NoiseReading;
import com.noisemap.repository.NoiseReadingRepository;
import com.noisemap.service.MapService.HeatmapPoint;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MapServiceTest {

    @Mock
    private NoiseReadingRepository noiseReadingRepository;

    @InjectMocks
    private MapService mapService;

    private List<NoiseReading> testReadings;

    @BeforeEach
    void setUp() {
        testReadings = new ArrayList<>();
        
        NoiseReading reading1 = new NoiseReading();
        reading1.setId(1L);
        reading1.setLatitude(39.9042);
        reading1.setLongitude(116.4074);
        reading1.setDecibelValue(45.0);
        reading1.setCreatedAt(LocalDateTime.now());
        testReadings.add(reading1);
        
        NoiseReading reading2 = new NoiseReading();
        reading2.setId(2L);
        reading2.setLatitude(39.9052);
        reading2.setLongitude(116.4084);
        reading2.setDecibelValue(65.0);
        reading2.setCreatedAt(LocalDateTime.now());
        testReadings.add(reading2);
        
        NoiseReading reading3 = new NoiseReading();
        reading3.setId(3L);
        reading3.setLatitude(39.9062);
        reading3.setLongitude(116.4094);
        reading3.setDecibelValue(80.0);
        reading3.setCreatedAt(LocalDateTime.now());
        testReadings.add(reading3);
    }

    @Test
    void testGenerateHeatmapData_WithData() {
        when(noiseReadingRepository.findInBoundsSince(
            anyDouble(), anyDouble(), anyDouble(), anyDouble(), any(LocalDateTime.class)
        )).thenReturn(testReadings);
        
        List<HeatmapPoint> heatmapPoints = mapService.generateHeatmapData(
            39.90, 39.91, 116.40, 116.41, 24, 10
        );
        
        assertNotNull(heatmapPoints, "Heatmap points should not be null");
        assertFalse(heatmapPoints.isEmpty(), "Heatmap points should not be empty");
        
        for (HeatmapPoint point : heatmapPoints) {
            assertTrue(point.getLatitude() >= 39.90 && point.getLatitude() <= 39.91,
                "Latitude should be within bounds");
            assertTrue(point.getLongitude() >= 116.40 && point.getLongitude() <= 116.41,
                "Longitude should be within bounds");
            assertTrue(point.getDecibelValue() > 0, "Decibel value should be positive");
            assertTrue(point.getIntensity() >= 0.2 && point.getIntensity() <= 1.0,
                "Intensity should be between 0.2 and 1.0");
            assertNotNull(point.getColor(), "Color should not be null");
        }
    }

    @Test
    void testGenerateHeatmapData_EmptyData() {
        when(noiseReadingRepository.findInBoundsSince(
            anyDouble(), anyDouble(), anyDouble(), anyDouble(), any(LocalDateTime.class)
        )).thenReturn(new ArrayList<>());
        
        List<HeatmapPoint> heatmapPoints = mapService.generateHeatmapData(
            39.90, 39.91, 116.40, 116.41, 24, 10
        );
        
        assertNotNull(heatmapPoints, "Heatmap points should not be null");
        assertTrue(heatmapPoints.isEmpty(), "Heatmap points should be empty when no data");
    }

    @Test
    void testGetLocationNoiseDetails_WithData() {
        when(noiseReadingRepository.findNearbySince(
            anyDouble(), anyDouble(), anyDouble(), any(LocalDateTime.class)
        )).thenReturn(testReadings);
        
        Map<String, Object> details = mapService.getLocationNoiseDetails(39.9042, 116.4074, 500);
        
        assertNotNull(details, "Details should not be null");
        assertTrue((Boolean) details.get("hasData"), "Should have data");
        assertTrue(details.containsKey("averageDecibel"), "Should contain average decibel");
        assertTrue(details.containsKey("noiseLevel"), "Should contain noise level");
        assertTrue(details.containsKey("readingCount"), "Should contain reading count");
        assertTrue(details.containsKey("hourlyCurve"), "Should contain hourly curve");
        assertTrue(details.containsKey("minDecibel"), "Should contain min decibel");
        assertTrue(details.containsKey("maxDecibel"), "Should contain max decibel");
        
        assertEquals(3, details.get("readingCount"), "Reading count should be 3");
    }

    @Test
    void testGetLocationNoiseDetails_EmptyData() {
        when(noiseReadingRepository.findNearbySince(
            anyDouble(), anyDouble(), anyDouble(), any(LocalDateTime.class)
        )).thenReturn(new ArrayList<>());
        
        Map<String, Object> details = mapService.getLocationNoiseDetails(39.9042, 116.4074, 500);
        
        assertNotNull(details, "Details should not be null");
        assertFalse((Boolean) details.get("hasData"), "Should not have data");
        assertEquals(1, details.size(), "Should only contain hasData field");
    }

    @Test
    void testHeatmapPointProperties() {
        HeatmapPoint point = new HeatmapPoint(39.9042, 116.4074, 55.0, 0.5, "#FFFF00");
        
        assertEquals(39.9042, point.getLatitude(), 0.0001);
        assertEquals(116.4074, point.getLongitude(), 0.0001);
        assertEquals(55.0, point.getDecibelValue(), 0.01);
        assertEquals(0.5, point.getIntensity(), 0.01);
        assertEquals("#FFFF00", point.getColor());
    }
}

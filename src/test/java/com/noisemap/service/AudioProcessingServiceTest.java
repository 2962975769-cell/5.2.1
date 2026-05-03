package com.noisemap.service;

import com.noisemap.service.AudioProcessingService.NoiseLevel;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(MockitoExtension.class)
class AudioProcessingServiceTest {

    @InjectMocks
    private AudioProcessingService audioProcessingService;

    private short[] quietSamples;
    private short[] moderateSamples;
    private short[] loudSamples;
    private short[] veryLoudSamples;

    @BeforeEach
    void setUp() {
        quietSamples = generateSamples(100);
        moderateSamples = generateSamples(500);
        loudSamples = generateSamples(2000);
        veryLoudSamples = generateSamples(5000);
    }

    private short[] generateSamples(int amplitude) {
        short[] samples = new short[1024];
        for (int i = 0; i < samples.length; i++) {
            samples[i] = (short) (amplitude * Math.sin(2 * Math.PI * i / 100));
        }
        return samples;
    }

    @Test
    void testCalculateDecibels_QuietSamples() {
        double decibels = audioProcessingService.calculateDecibels(quietSamples);
        assertTrue(decibels >= 0, "Decibels should be non-negative");
        System.out.println("Quiet samples decibels: " + decibels);
    }

    @Test
    void testCalculateDecibels_ModerateSamples() {
        double decibels = audioProcessingService.calculateDecibels(moderateSamples);
        assertTrue(decibels >= 0, "Decibels should be non-negative");
        System.out.println("Moderate samples decibels: " + decibels);
    }

    @Test
    void testCalculateDecibels_LoudSamples() {
        double decibels = audioProcessingService.calculateDecibels(loudSamples);
        assertTrue(decibels >= 0, "Decibels should be non-negative");
        System.out.println("Loud samples decibels: " + decibels);
    }

    @Test
    void testCalculateDecibels_VeryLoudSamples() {
        double decibels = audioProcessingService.calculateDecibels(veryLoudSamples);
        assertTrue(decibels >= 0, "Decibels should be non-negative");
        System.out.println("Very loud samples decibels: " + decibels);
    }

    @Test
    void testCalculateDecibels_EmptyArray() {
        double decibels = audioProcessingService.calculateDecibels(new short[0]);
        assertEquals(0.0, decibels, 0.01, "Empty array should return 0");
    }

    @Test
    void testCalculateDecibels_NullArray() {
        double decibels = audioProcessingService.calculateDecibels(null);
        assertEquals(0.0, decibels, 0.01, "Null array should return 0");
    }

    @Test
    void testGetNoiseLevel_Quiet() {
        NoiseLevel level = audioProcessingService.getNoiseLevel(35.0);
        assertEquals(NoiseLevel.QUIET, level);
        assertEquals("安静", level.getDescription());
        assertEquals("≤40dB", level.getRange());
        assertEquals("#00FF00", level.getColor());
    }

    @Test
    void testGetNoiseLevel_Moderate() {
        NoiseLevel level = audioProcessingService.getNoiseLevel(50.0);
        assertEquals(NoiseLevel.MODERATE, level);
        assertEquals("适中", level.getDescription());
        assertEquals("41-55dB", level.getRange());
        assertEquals("#FFFF00", level.getColor());
    }

    @Test
    void testGetNoiseLevel_Loud() {
        NoiseLevel level = audioProcessingService.getNoiseLevel(65.0);
        assertEquals(NoiseLevel.LOUD, level);
        assertEquals("嘈杂", level.getDescription());
        assertEquals("56-70dB", level.getRange());
        assertEquals("#FFA500", level.getColor());
    }

    @Test
    void testGetNoiseLevel_VeryLoud() {
        NoiseLevel level = audioProcessingService.getNoiseLevel(80.0);
        assertEquals(NoiseLevel.VERY_LOUD, level);
        assertEquals("非常嘈杂", level.getDescription());
        assertEquals("≥71dB", level.getRange());
        assertEquals("#FF0000", level.getColor());
    }

    @Test
    void testGetNoiseLevel_BoundaryValues() {
        assertEquals(NoiseLevel.QUIET, audioProcessingService.getNoiseLevel(40.0));
        assertEquals(NoiseLevel.MODERATE, audioProcessingService.getNoiseLevel(41.0));
        assertEquals(NoiseLevel.MODERATE, audioProcessingService.getNoiseLevel(55.0));
        assertEquals(NoiseLevel.LOUD, audioProcessingService.getNoiseLevel(56.0));
        assertEquals(NoiseLevel.LOUD, audioProcessingService.getNoiseLevel(70.0));
        assertEquals(NoiseLevel.VERY_LOUD, audioProcessingService.getNoiseLevel(71.0));
    }

    @Test
    void testCalculateAverageDecibels() {
        double[] decibels = {40.0, 50.0, 60.0};
        double average = audioProcessingService.calculateAverageDecibels(decibels);
        
        assertTrue(average > 50.0, "Energy average should be higher than arithmetic mean");
        assertTrue(average <= 60.0, "Energy average should not exceed max value");
    }

    @Test
    void testCalculateAverageDecibels_EmptyArray() {
        double average = audioProcessingService.calculateAverageDecibels(new double[0]);
        assertEquals(0.0, average, 0.01, "Empty array should return 0");
    }

    @Test
    void testCalculateAverageDecibels_NullArray() {
        double average = audioProcessingService.calculateAverageDecibels(null);
        assertEquals(0.0, average, 0.01, "Null array should return 0");
    }

    @Test
    void testCalculateAverageDecibels_SameValues() {
        double[] decibels = {50.0, 50.0, 50.0};
        double average = audioProcessingService.calculateAverageDecibels(decibels);
        assertEquals(50.0, average, 0.01, "Same values should average to same value");
    }
}

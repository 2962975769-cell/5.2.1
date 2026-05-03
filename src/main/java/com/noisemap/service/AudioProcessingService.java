package com.noisemap.service;

import org.springframework.stereotype.Service;

@Service
public class AudioProcessingService {

    private static final double REFERENCE_PRESSURE = 20.0; 
    private static final double CALIBRATION_OFFSET = -25.0; 
    private static final int SAMPLE_RATE = 44100;
    private static final int WINDOW_SIZE = 1024;

    public double calculateDecibels(short[] audioSamples) {
        if (audioSamples == null || audioSamples.length == 0) {
            return 0.0;
        }

        double sumSquared = 0.0;
        for (short sample : audioSamples) {
            sumSquared += sample * sample;
        }

        double rms = Math.sqrt(sumSquared / audioSamples.length);
        double db = 20 * Math.log10(rms / REFERENCE_PRESSURE) + CALIBRATION_OFFSET;
        return Math.max(0, db);
    }

    public double calculateDecibelsFromBytes(byte[] audioBytes, int bitDepth) {
        if (audioBytes == null || audioBytes.length == 0) {
            return 0.0;
        }

        short[] audioSamples = convertBytesToSamples(audioBytes, bitDepth);
        return calculateDecibels(audioSamples);
    }

    private short[] convertBytesToSamples(byte[] audioBytes, int bitDepth) {
        int bytesPerSample = bitDepth / 8;
        int sampleCount = audioBytes.length / bytesPerSample;
        short[] samples = new short[sampleCount];

        if (bitDepth == 16) {
            for (int i = 0; i < sampleCount; i++) {
                int byteIndex = i * 2;
                samples[i] = (short) ((audioBytes[byteIndex + 1] << 8) | (audioBytes[byteIndex] & 0xFF));
            }
        } else if (bitDepth == 8) {
            for (int i = 0; i < sampleCount; i++) {
                samples[i] = (short) ((audioBytes[i] - 128) * 256);
            }
        }

        return samples;
    }

    public NoiseLevel getNoiseLevel(double decibels) {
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

    public double calculateAverageDecibels(double[] decibelValues) {
        if (decibelValues == null || decibelValues.length == 0) {
            return 0.0;
        }

        double sumPower = 0.0;
        for (double db : decibelValues) {
            sumPower += Math.pow(10, db / 10);
        }

        double averagePower = sumPower / decibelValues.length;
        return 10 * Math.log10(averagePower);
    }

    public enum NoiseLevel {
        QUIET("安静", "≤40dB", "#00FF00", 0.2),
        MODERATE("适中", "41-55dB", "#FFFF00", 0.4),
        LOUD("嘈杂", "56-70dB", "#FFA500", 0.7),
        VERY_LOUD("非常嘈杂", "≥71dB", "#FF0000", 1.0);

        private final String description;
        private final String range;
        private final String color;
        private final double intensity;

        NoiseLevel(String description, String range, String color, double intensity) {
            this.description = description;
            this.range = range;
            this.color = color;
            this.intensity = intensity;
        }

        public String getDescription() {
            return description;
        }

        public String getRange() {
            return range;
        }

        public String getColor() {
            return color;
        }

        public double getIntensity() {
            return intensity;
        }
    }
}

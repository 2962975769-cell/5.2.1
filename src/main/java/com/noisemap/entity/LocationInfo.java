package com.noisemap.entity;

import jakarta.persistence.*;
import lombok.Data;
import java.time.LocalDateTime;

@Entity
@Data
@Table(name = "location_info")
public class LocationInfo {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Double latitude;

    @Column(nullable = false)
    private Double longitude;

    @Column(name = "place_name")
    private String placeName;

    @Column(name = "place_type")
    private String placeType;

    @Column(name = "address")
    private String address;

    @Column(name = "average_decibel")
    private Double averageDecibel = 0.0;

    @Column(name = "reading_count", nullable = false)
    private Integer readingCount = 0;

    @Column(name = "last_reading_time")
    private LocalDateTime lastReadingTime;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    public void addReading(Double decibelValue) {
        if (readingCount == 0) {
            averageDecibel = decibelValue;
        } else {
            double currentTotal = averageDecibel * readingCount;
            readingCount++;
            averageDecibel = (currentTotal + decibelValue) / readingCount;
        }
        lastReadingTime = LocalDateTime.now();
    }
}

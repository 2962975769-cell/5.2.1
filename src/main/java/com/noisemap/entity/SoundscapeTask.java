package com.noisemap.entity;

import jakarta.persistence.*;
import lombok.Data;
import java.time.LocalDateTime;

@Entity
@Data
@Table(name = "soundscape_tasks")
public class SoundscapeTask {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String title;

    @Column(length = 1000)
    private String description;

    @Column(nullable = false)
    private Double latitude;

    @Column(nullable = false)
    private Double longitude;

    @Column(name = "place_name")
    private String placeName;

    @Column(name = "radius_meters", nullable = false)
    private Integer radiusMeters = 100;

    @Column(name = "required_samples", nullable = false)
    private Integer requiredSamples = 5;

    @Column(name = "reward_points", nullable = false)
    private Integer rewardPoints = 50;

    @Column(name = "current_samples", nullable = false)
    private Integer currentSamples = 0;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TaskStatus status = TaskStatus.ACTIVE;

    @Column(name = "start_time")
    private LocalDateTime startTime;

    @Column(name = "end_time")
    private LocalDateTime endTime;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    public enum TaskStatus {
        ACTIVE, IN_PROGRESS, COMPLETED, EXPIRED
    }

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
        if (startTime == null) {
            startTime = LocalDateTime.now();
        }
        if (endTime == null) {
            endTime = LocalDateTime.now().plusDays(7);
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
        if (currentSamples >= requiredSamples && status == TaskStatus.ACTIVE) {
            status = TaskStatus.COMPLETED;
        } else if (currentSamples > 0 && currentSamples < requiredSamples && status == TaskStatus.ACTIVE) {
            status = TaskStatus.IN_PROGRESS;
        }
    }

    public void incrementCurrentSamples() {
        this.currentSamples++;
    }
}

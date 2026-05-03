package com.noisemap.entity;

import jakarta.persistence.*;
import lombok.Data;
import java.time.LocalDateTime;

@Entity
@Data
@Table(name = "user_tasks", uniqueConstraints = {
    @UniqueConstraint(columnNames = {"user_id", "task_id"})
})
public class UserTask {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "task_id", nullable = false)
    private Long taskId;

    @Column(name = "samples_submitted", nullable = false)
    private Integer samplesSubmitted = 0;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private UserTaskStatus status = UserTaskStatus.NOT_STARTED;

    @Column(name = "points_awarded", nullable = false)
    private Integer pointsAwarded = 0;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    public enum UserTaskStatus {
        NOT_STARTED, IN_PROGRESS, COMPLETED, EXPIRED
    }

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    public void incrementSamplesSubmitted() {
        this.samplesSubmitted++;
        if (samplesSubmitted > 0 && status == UserTaskStatus.NOT_STARTED) {
            status = UserTaskStatus.IN_PROGRESS;
        }
    }
}

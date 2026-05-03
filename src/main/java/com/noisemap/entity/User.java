package com.noisemap.entity;

import jakarta.persistence.*;
import lombok.Data;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;

@Entity
@Data
@Table(name = "users")
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true, nullable = false)
    private String username;

    @Column(nullable = false)
    private String password;

    @Column(unique = true, nullable = false)
    private String email;

    private String avatar;

    @Column(nullable = false)
    private Integer points = 0;

    @Column(name = "total_readings", nullable = false)
    private Integer totalReadings = 0;

    @Column(name = "current_theme")
    private String currentTheme = "default";

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "user_themes", joinColumns = @JoinColumn(name = "user_id"))
    @Column(name = "theme")
    private Set<String> unlockedThemes = new HashSet<>();

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
        if (unlockedThemes == null) {
            unlockedThemes = new HashSet<>();
        }
        unlockedThemes.add("default");
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    public void addPoints(Integer points) {
        this.points += points;
    }

    public void incrementTotalReadings() {
        this.totalReadings++;
    }

    public void unlockTheme(String theme) {
        if (unlockedThemes == null) {
            unlockedThemes = new HashSet<>();
        }
        unlockedThemes.add(theme);
    }
}

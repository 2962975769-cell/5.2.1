package com.noisemap.service;

import com.noisemap.entity.SoundscapeTask;
import com.noisemap.entity.Theme;
import com.noisemap.entity.User;
import com.noisemap.entity.UserTask;
import com.noisemap.repository.SoundscapeTaskRepository;
import com.noisemap.repository.ThemeRepository;
import com.noisemap.repository.UserRepository;
import com.noisemap.repository.UserTaskRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Service
public class TaskService {

    @Autowired
    private SoundscapeTaskRepository soundscapeTaskRepository;

    @Autowired
    private UserTaskRepository userTaskRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ThemeRepository themeRepository;

    public List<SoundscapeTask> getActiveTasks() {
        return soundscapeTaskRepository.findByStatusOrderByCreatedAtDesc(SoundscapeTask.TaskStatus.ACTIVE);
    }

    public List<SoundscapeTask> getActiveTasksNearby(double lat, double lng, double radiusMeters) {
        return soundscapeTaskRepository.findActiveTasksNearby(
            SoundscapeTask.TaskStatus.ACTIVE, lat, lng, radiusMeters
        );
    }

    public Optional<SoundscapeTask> getTaskById(Long taskId) {
        return soundscapeTaskRepository.findById(taskId);
    }

    @Transactional
    public UserTask joinTask(Long userId, Long taskId) {
        if (userTaskRepository.existsByUserIdAndTaskId(userId, taskId)) {
            return userTaskRepository.findByUserIdAndTaskId(userId, taskId)
                .orElseThrow(() -> new RuntimeException("Task not found"));
        }

        SoundscapeTask task = soundscapeTaskRepository.findById(taskId)
            .orElseThrow(() -> new RuntimeException("Task not found"));

        if (task.getStatus() != SoundscapeTask.TaskStatus.ACTIVE) {
            throw new RuntimeException("Task is not active");
        }

        UserTask userTask = new UserTask();
        userTask.setUserId(userId);
        userTask.setTaskId(taskId);
        userTask.setStatus(UserTask.UserTaskStatus.NOT_STARTED);

        return userTaskRepository.save(userTask);
    }

    @Transactional
    public Map<String, Object> submitTaskSample(Long userId, Long taskId, 
                                                   double userLat, double userLng) {
        Map<String, Object> result = new HashMap<>();
        
        SoundscapeTask task = soundscapeTaskRepository.findById(taskId)
            .orElseThrow(() -> new RuntimeException("Task not found"));

        if (task.getStatus() == SoundscapeTask.TaskStatus.COMPLETED) {
            result.put("success", false);
            result.put("message", "Task is already completed");
            return result;
        }

        if (task.getStatus() == SoundscapeTask.TaskStatus.EXPIRED) {
            result.put("success", false);
            result.put("message", "Task has expired");
            return result;
        }

        double distance = calculateDistance(userLat, userLng, task.getLatitude(), task.getLongitude());
        
        if (distance > task.getRadiusMeters()) {
            result.put("success", false);
            result.put("message", "You are too far from the task location");
            result.put("requiredDistance", task.getRadiusMeters());
            result.put("currentDistance", Math.round(distance));
            return result;
        }

        UserTask userTask = userTaskRepository.findByUserIdAndTaskId(userId, taskId)
            .orElseGet(() -> {
                UserTask newUserTask = new UserTask();
                newUserTask.setUserId(userId);
                newUserTask.setTaskId(taskId);
                newUserTask.setStatus(UserTask.UserTaskStatus.NOT_STARTED);
                return newUserTask;
            });

        userTask.incrementSamplesSubmitted();
        
        task.incrementCurrentSamples();
        
        if (userTask.getSamplesSubmitted() >= task.getRequiredSamples() && 
            userTask.getStatus() != UserTask.UserTaskStatus.COMPLETED) {
            
            userTask.setStatus(UserTask.UserTaskStatus.COMPLETED);
            userTask.setPointsAwarded(task.getRewardPoints());
            
            User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));
            user.addPoints(task.getRewardPoints());
            userRepository.save(user);
            
            result.put("pointsAwarded", task.getRewardPoints());
            result.put("taskCompleted", true);
        } else {
            result.put("taskCompleted", false);
        }

        userTaskRepository.save(userTask);
        soundscapeTaskRepository.save(task);

        result.put("success", true);
        result.put("samplesSubmitted", userTask.getSamplesSubmitted());
        result.put("requiredSamples", task.getRequiredSamples());
        result.put("remainingSamples", task.getRequiredSamples() - userTask.getSamplesSubmitted());
        
        return result;
    }

    public List<UserTask> getUserTasks(Long userId) {
        return userTaskRepository.findByUserId(userId);
    }

    public List<UserTask> getUserActiveTasks(Long userId) {
        return userTaskRepository.findByUserIdAndStatus(userId, UserTask.UserTaskStatus.IN_PROGRESS);
    }

    public List<Theme> getAvailableThemes() {
        return themeRepository.findByIsActiveTrue();
    }

    @Transactional
    public Map<String, Object> redeemTheme(Long userId, String themeName) {
        Map<String, Object> result = new HashMap<>();
        
        User user = userRepository.findById(userId)
            .orElseThrow(() -> new RuntimeException("User not found"));

        Theme theme = themeRepository.findByName(themeName)
            .orElseThrow(() -> new RuntimeException("Theme not found"));

        if (!theme.getIsActive()) {
            result.put("success", false);
            result.put("message", "Theme is not available");
            return result;
        }

        if (user.getUnlockedThemes() != null && user.getUnlockedThemes().contains(themeName)) {
            result.put("success", false);
            result.put("message", "You already have this theme");
            return result;
        }

        if (user.getPoints() < theme.getRequiredPoints()) {
            result.put("success", false);
            result.put("message", "Not enough points");
            result.put("requiredPoints", theme.getRequiredPoints());
            result.put("currentPoints", user.getPoints());
            return result;
        }

        user.setPoints(user.getPoints() - theme.getRequiredPoints());
        user.unlockTheme(themeName);
        userRepository.save(user);

        result.put("success", true);
        result.put("message", "Theme redeemed successfully");
        result.put("remainingPoints", user.getPoints());
        result.put("unlockedTheme", themeName);
        
        return result;
    }

    @Transactional
    public Map<String, Object> setCurrentTheme(Long userId, String themeName) {
        Map<String, Object> result = new HashMap<>();
        
        User user = userRepository.findById(userId)
            .orElseThrow(() -> new RuntimeException("User not found"));

        if (user.getUnlockedThemes() == null || !user.getUnlockedThemes().contains(themeName)) {
            result.put("success", false);
            result.put("message", "Theme not unlocked");
            return result;
        }

        user.setCurrentTheme(themeName);
        userRepository.save(user);

        result.put("success", true);
        result.put("message", "Theme set successfully");
        result.put("currentTheme", themeName);
        
        return result;
    }

    public Map<String, Object> getUserThemeInfo(Long userId) {
        Map<String, Object> result = new HashMap<>();
        
        User user = userRepository.findById(userId)
            .orElseThrow(() -> new RuntimeException("User not found"));

        result.put("currentTheme", user.getCurrentTheme());
        result.put("unlockedThemes", user.getUnlockedThemes());
        result.put("points", user.getPoints());
        
        Optional<Theme> currentThemeOpt = themeRepository.findByName(user.getCurrentTheme());
        if (currentThemeOpt.isPresent()) {
            Theme currentTheme = currentThemeOpt.get();
            result.put("themeColors", Map.of(
                "primaryColor", currentTheme.getPrimaryColor(),
                "secondaryColor", currentTheme.getSecondaryColor(),
                "accentColor", currentTheme.getAccentColor(),
                "backgroundColor", currentTheme.getBackgroundColor()
            ));
        }
        
        return result;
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

    @Transactional
    public void checkExpiredTasks() {
        LocalDateTime now = LocalDateTime.now();
        List<SoundscapeTask> expiredTasks = soundscapeTaskRepository.findExpiredTasks(
            SoundscapeTask.TaskStatus.ACTIVE, now
        );
        
        for (SoundscapeTask task : expiredTasks) {
            task.setStatus(SoundscapeTask.TaskStatus.EXPIRED);
            soundscapeTaskRepository.save(task);
            
            List<UserTask> userTasks = userTaskRepository.findByTaskId(task.getId());
            for (UserTask userTask : userTasks) {
                if (userTask.getStatus() != UserTask.UserTaskStatus.COMPLETED) {
                    userTask.setStatus(UserTask.UserTaskStatus.EXPIRED);
                    userTaskRepository.save(userTask);
                }
            }
        }
    }
}

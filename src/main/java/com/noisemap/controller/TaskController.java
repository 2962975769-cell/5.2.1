package com.noisemap.controller;

import com.noisemap.entity.SoundscapeTask;
import com.noisemap.entity.Theme;
import com.noisemap.entity.UserTask;
import com.noisemap.security.JwtTokenUtil;
import com.noisemap.service.TaskService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/api/tasks")
public class TaskController {

    @Autowired
    private TaskService taskService;

    @Autowired
    private JwtTokenUtil jwtTokenUtil;

    @GetMapping("/active")
    public ResponseEntity<List<SoundscapeTask>> getActiveTasks() {
        List<SoundscapeTask> tasks = taskService.getActiveTasks();
        return ResponseEntity.ok(tasks);
    }

    @GetMapping("/nearby")
    public ResponseEntity<List<SoundscapeTask>> getNearbyTasks(
            @RequestParam double lat,
            @RequestParam double lng,
            @RequestParam(defaultValue = "5000") double radiusMeters) {
        
        List<SoundscapeTask> tasks = taskService.getActiveTasksNearby(lat, lng, radiusMeters);
        return ResponseEntity.ok(tasks);
    }

    @GetMapping("/{taskId}")
    public ResponseEntity<?> getTaskById(@PathVariable Long taskId) {
        Optional<SoundscapeTask> task = taskService.getTaskById(taskId);
        
        if (task.isPresent()) {
            return ResponseEntity.ok(task.get());
        } else {
            return ResponseEntity.notFound().build();
        }
    }

    @PostMapping("/{taskId}/join")
    public ResponseEntity<?> joinTask(
            @RequestHeader("Authorization") String authHeader,
            @PathVariable Long taskId) {
        
        String token = authHeader.substring(7);
        Long userId = jwtTokenUtil.extractUserId(token);
        
        try {
            UserTask userTask = taskService.joinTask(userId, taskId);
            return ResponseEntity.ok(userTask);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    @PostMapping("/{taskId}/submit")
    public ResponseEntity<?> submitTaskSample(
            @RequestHeader("Authorization") String authHeader,
            @PathVariable Long taskId,
            @RequestBody SubmitSampleRequest request) {
        
        String token = authHeader.substring(7);
        Long userId = jwtTokenUtil.extractUserId(token);
        
        Map<String, Object> result = taskService.submitTaskSample(
            userId, taskId, request.getLatitude(), request.getLongitude()
        );
        
        return ResponseEntity.ok(result);
    }

    @GetMapping("/my-tasks")
    public ResponseEntity<List<UserTask>> getMyTasks(
            @RequestHeader("Authorization") String authHeader) {
        
        String token = authHeader.substring(7);
        Long userId = jwtTokenUtil.extractUserId(token);
        
        List<UserTask> tasks = taskService.getUserTasks(userId);
        return ResponseEntity.ok(tasks);
    }

    @GetMapping("/my-tasks/active")
    public ResponseEntity<List<UserTask>> getMyActiveTasks(
            @RequestHeader("Authorization") String authHeader) {
        
        String token = authHeader.substring(7);
        Long userId = jwtTokenUtil.extractUserId(token);
        
        List<UserTask> tasks = taskService.getUserActiveTasks(userId);
        return ResponseEntity.ok(tasks);
    }

    @GetMapping("/themes")
    public ResponseEntity<List<Theme>> getAvailableThemes() {
        List<Theme> themes = taskService.getAvailableThemes();
        return ResponseEntity.ok(themes);
    }

    @PostMapping("/themes/{themeName}/redeem")
    public ResponseEntity<?> redeemTheme(
            @RequestHeader("Authorization") String authHeader,
            @PathVariable String themeName) {
        
        String token = authHeader.substring(7);
        Long userId = jwtTokenUtil.extractUserId(token);
        
        Map<String, Object> result = taskService.redeemTheme(userId, themeName);
        return ResponseEntity.ok(result);
    }

    @PostMapping("/themes/{themeName}/set")
    public ResponseEntity<?> setCurrentTheme(
            @RequestHeader("Authorization") String authHeader,
            @PathVariable String themeName) {
        
        String token = authHeader.substring(7);
        Long userId = jwtTokenUtil.extractUserId(token);
        
        Map<String, Object> result = taskService.setCurrentTheme(userId, themeName);
        return ResponseEntity.ok(result);
    }

    @GetMapping("/themes/my-info")
    public ResponseEntity<?> getMyThemeInfo(
            @RequestHeader("Authorization") String authHeader) {
        
        String token = authHeader.substring(7);
        Long userId = jwtTokenUtil.extractUserId(token);
        
        Map<String, Object> info = taskService.getUserThemeInfo(userId);
        return ResponseEntity.ok(info);
    }

    public static class SubmitSampleRequest {
        private double latitude;
        private double longitude;

        public double getLatitude() {
            return latitude;
        }

        public void setLatitude(double latitude) {
            this.latitude = latitude;
        }

        public double getLongitude() {
            return longitude;
        }

        public void setLongitude(double longitude) {
            this.longitude = longitude;
        }
    }
}

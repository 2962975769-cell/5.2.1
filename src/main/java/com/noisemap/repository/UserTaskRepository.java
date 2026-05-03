package com.noisemap.repository;

import com.noisemap.entity.UserTask;
import com.noisemap.entity.UserTask.UserTaskStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UserTaskRepository extends JpaRepository<UserTask, Long> {
    
    Optional<UserTask> findByUserIdAndTaskId(Long userId, Long taskId);
    
    List<UserTask> findByUserId(Long userId);
    
    List<UserTask> findByUserIdAndStatus(Long userId, UserTaskStatus status);
    
    List<UserTask> findByTaskId(Long taskId);
    
    boolean existsByUserIdAndTaskId(Long userId, Long taskId);
}

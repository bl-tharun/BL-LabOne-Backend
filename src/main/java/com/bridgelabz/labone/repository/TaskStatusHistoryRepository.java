package com.bridgelabz.labone.repository;

import com.bridgelabz.labone.entity.TaskStatusHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TaskStatusHistoryRepository extends JpaRepository<TaskStatusHistory, Long> {

    List<TaskStatusHistory> findByTaskIdOrderByChangedAtAscIdAsc(String taskId);

    @Modifying(flushAutomatically = true)
    @Query("DELETE FROM TaskStatusHistory h WHERE h.taskId = :taskId")
    void deleteByTaskId(@Param("taskId") String taskId);
}

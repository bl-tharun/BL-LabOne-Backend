package com.bridgelabz.labone.repository;

import com.bridgelabz.labone.entity.Task;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface TaskRepository extends JpaRepository<Task, String> {

    /** Serialises changes to one task, including the status a timesheet entry writes (TS-04). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM Task t WHERE t.id = :id")
    Optional<Task> findByIdForUpdate(@Param("id") String id);

    /**
     * Tasks matching the filters. {@code allTasks} skips the scope check. Otherwise a task is listed when its assignee
     * is in {@code visibleUserIds} or, unless {@code assignedOnly}, when the caller can see its project: the same rule
     * as {@link ProjectRepository#findWithFilters}. {@code q} matches the title, project or assignee by name.
     */
    @Query("""
            SELECT t FROM Task t
            WHERE (:q IS NULL
                   OR LOWER(t.title) LIKE LOWER(CONCAT('%', :q, '%'))
                   OR EXISTS (SELECT 1 FROM Project qp
                               WHERE qp.id = t.projectId AND LOWER(qp.name) LIKE LOWER(CONCAT('%', :q, '%')))
                   OR EXISTS (SELECT 1 FROM AppUser qu
                               WHERE qu.id = t.assigneeId AND LOWER(qu.fullName) LIKE LOWER(CONCAT('%', :q, '%'))))
            AND (:projectId IS NULL OR t.projectId = :projectId)
            AND (:assigneeId IS NULL OR t.assigneeId = :assigneeId)
            AND (:status IS NULL OR t.status = :status)
            AND (:overdue = false OR (t.status <> 'DONE' AND t.dueDate < :today))
            AND (:unassigned = false OR (t.status <> 'DONE' AND t.assigneeId IS NULL))
            AND (:allTasks = true
                 OR t.assigneeId IN :visibleUserIds
                 OR (:assignedOnly = false
                     AND EXISTS (SELECT 1 FROM Project p
                                  WHERE p.id = t.projectId
                                    AND (p.coeLabId = :scopeCoeLabId
                                         OR p.leadId IN :visibleUserIds
                                         OR EXISTS (SELECT 1 FROM ProjectMember m
                                                     WHERE m.projectId = p.id AND m.userId IN :visibleUserIds)))))
            """)
    Page<Task> findWithFilters(
            @Param("q") String q,
            @Param("projectId") String projectId,
            @Param("assigneeId") String assigneeId,
            @Param("status") String status,
            @Param("overdue") boolean overdue,
            @Param("unassigned") boolean unassigned,
            @Param("today") LocalDate today,
            @Param("allTasks") boolean allTasks,
            @Param("assignedOnly") boolean assignedOnly,
            @Param("scopeCoeLabId") String scopeCoeLabId,
            @Param("visibleUserIds") Collection<String> visibleUserIds,
            Pageable pageable);

    /** Minutes logged per task, by everyone; tasks without entries are left out. */
    @Query("""
            SELECT e.taskId AS taskId, SUM(e.minutes) AS minutes
              FROM TimesheetEntry e
             WHERE e.taskId IN :taskIds
             GROUP BY e.taskId
            """)
    List<TaskMinutes> findLoggedMinutes(@Param("taskIds") Collection<String> taskIds);

    interface TaskMinutes {
        String getTaskId();
        Long getMinutes();
    }
}

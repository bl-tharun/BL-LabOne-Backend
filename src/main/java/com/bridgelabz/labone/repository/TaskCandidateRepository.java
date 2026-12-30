package com.bridgelabz.labone.repository;

import com.bridgelabz.labone.dto.response.ScopeContext;
import com.bridgelabz.labone.dto.response.TaskCandidateResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/** People a task can be assigned to, best match first (TSK-04). */
public interface TaskCandidateRepository {

    /**
     * Active people in the caller's scope, ranked below the caller and from CoE Lab Head down. Ordered by number of
     * the task's skills they have, total level in those skills, free hours, project membership, then name; the
     * pageable's sort is ignored.
     *
     * @param q optional; matches the name or email
     */
    Page<TaskCandidateResponse> findCandidates(ScopeContext scope, String taskId, String projectId, String q,
                                               Pageable pageable);
}

package com.bridgelabz.labone.dto.response;

import java.util.List;

/**
 * Someone the caller may assign a task to (TSK-04).
 *
 * @param matchedSkills    the task's skills this person has
 * @param plannedHoursWeek planned hours on ACTIVE projects, as in the workload report
 * @param freeHours        weekly capacity minus planned hours; negative when over-planned
 * @param projectMember    false: assigning adds them to the project
 * @param openTasks        tasks assigned to them on any project that aren't done
 */
public record TaskCandidateResponse(
        String userId,
        String fullName,
        String designationCode,
        String designationName,
        List<String> matchedSkills,
        int capacityHours,
        int plannedHoursWeek,
        int freeHours,
        boolean projectMember,
        int openTasks
) {
}

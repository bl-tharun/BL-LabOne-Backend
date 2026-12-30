package com.bridgelabz.labone.dto.response;

import java.util.List;

/**
 * @param history status changes, oldest first
 */
public record TaskDetailResponse(TaskResponse task, List<TaskHistoryResponse> history) {
}

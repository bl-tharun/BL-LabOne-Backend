package com.bridgelabz.labone.service.impl;

import com.bridgelabz.labone.constant.AppConstants;
import com.bridgelabz.labone.constant.AuditConstants;
import com.bridgelabz.labone.dto.request.TimesheetEntryRequest;
import com.bridgelabz.labone.dto.request.TimesheetSubmitRequest;
import com.bridgelabz.labone.dto.response.ScopeContext;
import com.bridgelabz.labone.dto.response.TimesheetDayResponse;
import com.bridgelabz.labone.dto.response.TimesheetEntryResponse;
import com.bridgelabz.labone.dto.response.TimesheetWeekResponse;
import com.bridgelabz.labone.entity.TimesheetDay;
import com.bridgelabz.labone.entity.TimesheetEntry;
import com.bridgelabz.labone.exception.BusinessRuleException;
import com.bridgelabz.labone.exception.ConflictException;
import com.bridgelabz.labone.exception.ResourceNotFoundException;
import com.bridgelabz.labone.repository.TimesheetDayRepository;
import com.bridgelabz.labone.repository.TimesheetEntryRepository;
import com.bridgelabz.labone.repository.TimesheetReferenceRepository;
import com.bridgelabz.labone.repository.TimesheetReferenceRepository.TaskRef;
import com.bridgelabz.labone.repository.TimesheetReferenceRepository.TaskStatusChange;
import com.bridgelabz.labone.service.AuditService;
import com.bridgelabz.labone.service.ScopeService;
import com.bridgelabz.labone.service.TimesheetService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Enforces TS-02, TS-03, TS-05, TS-08, AUTH-04, AUD-01, and NFR-10 (IST working week Mon-Sat)
 * with READ_COMMITTED isolation and pessimistic row locking on timesheet_day.
 */
@Service
public class TimesheetServiceImpl implements TimesheetService {

    private static final String STATUS_DRAFT = "DRAFT";
    private static final String STATUS_RETURNED = "RETURNED";
    private static final String STATUS_SUBMITTED = "SUBMITTED";
    private static final String STATUS_APPROVED = "APPROVED";

    private static final int MIN_ENTRY_MINUTES = 30;
    private static final int MAX_DAY_MINUTES = 960;
    private static final int MINUTE_STEP = 30;
    private static final int TEN_HOURS_MINUTES = 600;

    private static final Set<String> VALID_ACTIVITY_TYPES = Set.of(
            "PROJECT_WORK", "CLASS", "DOUBT_CLEARING", "EVALUATION",
            "MEETING", "INTERVIEW", "LEARNING", "OTHER"
    );
    private static final Set<String> VALID_WORK_STATUSES = Set.of(
            "IN_PROGRESS", "COMPLETED", "BLOCKED"
    );

    private final TimesheetDayRepository dayRepository;
    private final TimesheetEntryRepository entryRepository;
    private final TimesheetReferenceRepository referenceRepository;
    private final ScopeService scopeService;
    private final AuditService auditService;
    private final Clock clock;
    private final EntityManager entityManager;
    private final TransactionTemplate readCommittedTx;

    public TimesheetServiceImpl(
            TimesheetDayRepository dayRepository,
            TimesheetEntryRepository entryRepository,
            TimesheetReferenceRepository referenceRepository,
            ScopeService scopeService,
            AuditService auditService,
            Clock clock,
            PlatformTransactionManager transactionManager,
            EntityManager entityManager) {
        this.dayRepository = Objects.requireNonNull(dayRepository, "dayRepository must not be null");
        this.entryRepository = Objects.requireNonNull(entryRepository, "entryRepository must not be null");
        this.referenceRepository = Objects.requireNonNull(referenceRepository, "referenceRepository must not be null");
        this.scopeService = Objects.requireNonNull(scopeService, "scopeService must not be null");
        this.auditService = Objects.requireNonNull(auditService, "auditService must not be null");
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
        this.entityManager = Objects.requireNonNull(entityManager, "entityManager must not be null");
        Objects.requireNonNull(transactionManager, "transactionManager must not be null");
        this.readCommittedTx = new TransactionTemplate(transactionManager);
        this.readCommittedTx.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
        this.readCommittedTx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRED);
    }

    @Override
    @Transactional(readOnly = true)
    public TimesheetWeekResponse getMyWeek(LocalDate week) {
        ScopeContext scope = requireLoggingUser();
        LocalDate anchor = week != null ? week : todayIst();
        LocalDate weekStart = anchor.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        LocalDate weekEnd = weekStart.plusDays(5); // Monday to Saturday

        List<TimesheetDay> storedDays = dayRepository.findByUserIdAndWorkDateBetweenOrderByWorkDateAsc(
                scope.userId(), weekStart, weekEnd);
        Map<LocalDate, TimesheetDay> dayByDate = new HashMap<>();
        List<String> dayIds = new ArrayList<>();
        for (TimesheetDay d : storedDays) {
            dayByDate.put(d.getWorkDate(), d);
            dayIds.add(d.getId());
        }

        List<TimesheetEntry> allEntries = dayIds.isEmpty()
                ? List.of()
                : entryRepository.findByTimesheetDayIdInOrderByWorkDateAscCreatedAtAsc(dayIds);

        Map<String, List<TimesheetEntryResponse>> entriesByDayId = new HashMap<>();
        for (TimesheetEntryResponse entryResponse : enrichEntries(allEntries)) {
            entriesByDayId.computeIfAbsent(entryResponse.timesheetDayId(), k -> new ArrayList<>())
                    .add(entryResponse);
        }

        List<TimesheetDayResponse> days = new ArrayList<>(6);
        int totalWeekMinutes = 0;
        for (int i = 0; i < 6; i++) {
            LocalDate date = weekStart.plusDays(i);
            TimesheetDay stored = dayByDate.get(date);
            if (stored == null) {
                days.add(new TimesheetDayResponse(
                        null, scope.userId(), date, STATUS_DRAFT, 0,
                        false, false, null, null, null, null, null, null, null, List.of()));
            } else {
                int total = stored.getTotalMinutes() != null ? stored.getTotalMinutes() : 0;
                totalWeekMinutes += total;
                days.add(toDayResponse(stored, entriesByDayId.getOrDefault(stored.getId(), List.of())));
            }
        }

        return new TimesheetWeekResponse(
                weekStart, weekEnd, AppConstants.DAILY_TARGET_MINUTES, totalWeekMinutes, days);
    }

    @Override
    public TimesheetEntryResponse addEntry(LocalDate date, TimesheetEntryRequest request) {
        ScopeContext scope = requireLoggingUser();
        validateWorkDate(date);
        ValidatedEntry validated = parseAndValidateBasicFields(request);
        validateEntryReferences(validated, scope.userId(), true, true);

        // Attempt 1: lock and update immediately when timesheet_day already exists.
        TimesheetEntryResponse existingDayResult = readCommittedTx.execute(
                status -> tryAddToExistingLockedDay(scope.userId(), date, validated, false));
        if (existingDayResult != null) {
            return existingDayResult;
        }

        // Day did not exist yet: insert and audit the new draft day in the same short transaction first
        // so concurrent first-entry requests start their locking transaction after the row is committed.
        String candidateDayId = UUID.randomUUID().toString();
        try {
            readCommittedTx.executeWithoutResult(status -> {
                referenceRepository.insertDraftDayIfAbsent(candidateDayId, scope.userId(), date);
                dayRepository.findForUpdateByUserIdAndWorkDate(scope.userId(), date)
                        .filter(day -> candidateDayId.equals(day.getId()))
                        .ifPresent(day -> auditService.log(
                                AuditConstants.CREATE,
                                AuditConstants.ENTITY_TIMESHEET_DAY,
                                day.getId(),
                                scope.userId(),
                                "Timesheet day created for " + date,
                                null,
                                toDayResponse(day, List.of())));
            });
        } catch (DuplicateKeyException ignored) {
            // Another concurrent request created the day row first; Attempt 2 below locks and reuses it.
        }

        return readCommittedTx.execute(
                status -> tryAddToExistingLockedDay(scope.userId(), date, validated, true));
    }

    private TimesheetEntryResponse tryAddToExistingLockedDay(
            String userId, LocalDate date, ValidatedEntry validated, boolean requireDayPresent) {
        TimesheetDay day = requireDayPresent
                ? dayRepository.findForUpdateByUserIdAndWorkDate(userId, date)
                        .orElseThrow(() -> new ResourceNotFoundException("TimesheetDay", date.toString()))
                : dayRepository.findForUpdateByUserIdAndWorkDate(userId, date).orElse(null);
        if (day == null) {
            return null;
        }
        requireEditableDay(day);

        long existingTotal = entryRepository.sumMinutesByTimesheetDayId(day.getId());
        long newTotal = existingTotal + validated.minutes();
        if (newTotal > MAX_DAY_MINUTES) {
            throw new BusinessRuleException("Daily total cannot exceed 960 minutes (16 hours)");
        }

        TimesheetEntry entry = new TimesheetEntry();
        entry.setTimesheetDayId(day.getId());
        entry.setUserId(userId);
        entry.setWorkDate(date);
        entry.setActivityType(validated.activityType());
        entry.setProjectId(validated.projectId());
        entry.setTaskId(validated.taskId());
        entry.setMinutes(validated.minutes());
        entry.setWorkStatus(validated.workStatus());
        entry.setDescription(validated.description());
        entry.setAutoAdded(Boolean.FALSE);

        TimesheetEntry saved = entryRepository.saveAndFlush(entry);
        day.setTotalMinutes((int) entryRepository.sumMinutesByTimesheetDayId(day.getId()));
        dayRepository.save(day);

        if (validated.taskId() != null && validated.workStatus() != null) {
            syncTaskAndAudit(validated.taskId(), validated.workStatus(), validated.description(), userId);
        }

        TimesheetEntryResponse response = enrichSingleEntry(saved);
        auditService.log(AuditConstants.CREATE, AuditConstants.ENTITY_TIMESHEET_ENTRY, saved.getId(), userId,
                "Timesheet entry added for " + date + " (" + saved.getMinutes() + " min)", null, response);
        return response;
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public TimesheetEntryResponse updateEntry(String entryId, TimesheetEntryRequest request) {
        ScopeContext scope = requireLoggingUser();
        ValidatedEntry validated = parseAndValidateBasicFields(request);
        TimesheetEntry entry = findOwnedEntryOrThrow(entryId, scope.userId());

        TimesheetDay day = dayRepository.findForUpdateById(entry.getTimesheetDayId())
                .orElseThrow(() -> new ResourceNotFoundException("TimesheetDay", entry.getTimesheetDayId()));
        requireEditableDay(day);

        refreshOwnedEntryOrThrow(entry, entryId, scope.userId());

        String previousProjectId = entry.getProjectId();
        String previousTaskId = entry.getTaskId();
        String previousWorkStatus = entry.getWorkStatus();
        boolean projectOrTaskChanged = !Objects.equals(previousProjectId, validated.projectId())
                || !Objects.equals(previousTaskId, validated.taskId());
        boolean taskOrStatusChanged = !Objects.equals(previousTaskId, validated.taskId())
                || !Objects.equals(previousWorkStatus, validated.workStatus());

        validateEntryReferences(validated, scope.userId(), projectOrTaskChanged, taskOrStatusChanged);

        long currentDayTotal = entryRepository.sumMinutesByTimesheetDayId(day.getId());
        int oldMinutes = entry.getMinutes() != null ? entry.getMinutes() : 0;
        long newTotal = currentDayTotal - oldMinutes + validated.minutes();
        if (newTotal > MAX_DAY_MINUTES) {
            throw new BusinessRuleException("Daily total cannot exceed 960 minutes (16 hours)");
        }

        TimesheetEntryResponse before = enrichSingleEntry(entry);
        entry.setActivityType(validated.activityType());
        entry.setProjectId(validated.projectId());
        entry.setTaskId(validated.taskId());
        entry.setMinutes(validated.minutes());
        entry.setWorkStatus(validated.workStatus());
        entry.setDescription(validated.description());

        TimesheetEntry saved = entryRepository.saveAndFlush(entry);
        day.setTotalMinutes((int) entryRepository.sumMinutesByTimesheetDayId(day.getId()));
        dayRepository.save(day);

        if (validated.taskId() != null && validated.workStatus() != null && taskOrStatusChanged) {
            syncTaskAndAudit(validated.taskId(), validated.workStatus(), validated.description(), scope.userId());
        }

        TimesheetEntryResponse after = enrichSingleEntry(saved);
        auditService.log(AuditConstants.UPDATE, AuditConstants.ENTITY_TIMESHEET_ENTRY, saved.getId(), scope.userId(),
                "Timesheet entry updated for " + day.getWorkDate(), before, after);
        return after;
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void deleteEntry(String entryId) {
        ScopeContext scope = requireLoggingUser();
        TimesheetEntry entry = findOwnedEntryOrThrow(entryId, scope.userId());

        TimesheetDay day = dayRepository.findForUpdateById(entry.getTimesheetDayId())
                .orElseThrow(() -> new ResourceNotFoundException("TimesheetDay", entry.getTimesheetDayId()));
        requireEditableDay(day);

        refreshOwnedEntryOrThrow(entry, entryId, scope.userId());

        TimesheetEntryResponse before = enrichSingleEntry(entry);
        entryRepository.delete(entry);
        entryRepository.flush();

        day.setTotalMinutes((int) entryRepository.sumMinutesByTimesheetDayId(day.getId()));
        dayRepository.save(day);

        auditService.log(AuditConstants.DELETE, AuditConstants.ENTITY_TIMESHEET_ENTRY, entryId, scope.userId(),
                "Timesheet entry deleted for " + day.getWorkDate(), before, null);
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public TimesheetDayResponse submitDay(LocalDate date, TimesheetSubmitRequest request) {
        ScopeContext scope = requireLoggingUser();
        validateWorkDate(date);

        TimesheetDay day = dayRepository.findForUpdateByUserIdAndWorkDate(scope.userId(), date)
                .orElseThrow(() -> new BusinessRuleException(
                        "Cannot submit an empty timesheet day; add at least one entry"));

        if (STATUS_SUBMITTED.equals(day.getStatus()) || STATUS_APPROVED.equals(day.getStatus())) {
            throw new ConflictException("Timesheet day is already " + day.getStatus());
        }
        if (!STATUS_DRAFT.equals(day.getStatus()) && !STATUS_RETURNED.equals(day.getStatus())) {
            throw new ConflictException("Timesheet day is " + day.getStatus() + " and cannot be submitted");
        }

        List<TimesheetEntry> entries = entryRepository.findByTimesheetDayIdOrderByCreatedAtAsc(day.getId());
        int totalMinutes = (int) entryRepository.sumMinutesByTimesheetDayId(day.getId());
        if (entries.isEmpty() || totalMinutes < MIN_ENTRY_MINUTES) {
            throw new BusinessRuleException("Cannot submit an empty timesheet day; add at least one entry");
        }
        if (totalMinutes > MAX_DAY_MINUTES) {
            throw new BusinessRuleException("Daily total cannot exceed 960 minutes (16 hours)");
        }

        List<TimesheetEntryResponse> entryResponses = enrichEntries(entries);
        TimesheetDayResponse before = toDayResponse(day, entryResponses);

        day.setTotalMinutes(totalMinutes);
        day.setStatus(STATUS_SUBMITTED);
        day.setSubmittedAt(Instant.now(clock));
        day.setBlockers(request != null ? normalizeOptional(request.getBlockers()) : null);
        day.setNextPlan(request != null ? normalizeOptional(request.getNextPlan()) : null);
        day.setReviewerId(null);
        day.setReviewedAt(null);
        day.setReviewNote(null);

        TimesheetDay saved = dayRepository.save(day);
        TimesheetDayResponse after = toDayResponse(saved, entryResponses);

        auditService.log(AuditConstants.SUBMIT, AuditConstants.ENTITY_TIMESHEET_DAY, saved.getId(), scope.userId(),
                "Timesheet day submitted for " + date + " (" + totalMinutes + " min)", before, after);
        return after;
    }



    private void syncTaskAndAudit(String taskId, String workStatus, String description, String userId) {
        referenceRepository.syncTaskStatusFromEntry(taskId, workStatus, description, userId)
                .ifPresent(change -> auditService.log(
                        AuditConstants.UPDATE,
                        AuditConstants.ENTITY_TASK,
                        change.taskId(),
                        userId,
                        "Task status updated from " + change.oldStatus() + " to " + change.newStatus()
                                + " via timesheet entry",
                        new TaskAuditSnapshot(change.oldStatus(), change.oldBlockedReason(), change.oldVersion()),
                        new TaskAuditSnapshot(change.newStatus(), change.newBlockedReason(), change.newVersion())));
    }

    private ScopeContext requireLoggingUser() {
        ScopeContext scope = scopeService.currentScope();
        if (scope == null || !referenceRepository.isLoggingDesignation(scope.designationCode())) {
            throw new AccessDeniedException("Only time-logging designations can manage timesheets");
        }
        return scope;
    }

    private void refreshOwnedEntryOrThrow(TimesheetEntry entry, String entryId, String userId) {
        try {
            entityManager.refresh(entry);
        } catch (EntityNotFoundException ex) {
            throw new ResourceNotFoundException("TimesheetEntry", entryId);
        }
        if (!userId.equals(entry.getUserId())) {
            throw new ResourceNotFoundException("TimesheetEntry", entryId);
        }
    }

    private TimesheetEntry findOwnedEntryOrThrow(String entryId, String userId) {
        TimesheetEntry entry = entryRepository.findById(entryId)
                .orElseThrow(() -> new ResourceNotFoundException("TimesheetEntry", entryId));
        if (!userId.equals(entry.getUserId())) {
            throw new ResourceNotFoundException("TimesheetEntry", entryId);
        }
        return entry;
    }

    private LocalDate todayIst() {
        return LocalDate.now(clock.withZone(AppConstants.ZONE_IST));
    }

    private void validateWorkDate(LocalDate date) {
        if (date == null) {
            throw new BusinessRuleException("Work date is required");
        }
        if (date.getDayOfWeek() == DayOfWeek.SUNDAY) {
            throw new BusinessRuleException("Sundays are not working days");
        }
        if (date.isAfter(todayIst())) {
            throw new BusinessRuleException("Cannot log or submit timesheets for future dates");
        }
    }

    private static void requireEditableDay(TimesheetDay day) {
        if (!STATUS_DRAFT.equals(day.getStatus()) && !STATUS_RETURNED.equals(day.getStatus())) {
            throw new ConflictException("Timesheet day is " + day.getStatus() + " and cannot be modified");
        }
    }

    private ValidatedEntry parseAndValidateBasicFields(TimesheetEntryRequest request) {
        if (request == null) {
            throw new BusinessRuleException("Timesheet entry request is required");
        }
        String activityType = request.getActivityType() == null
                ? "" : request.getActivityType().strip().toUpperCase(Locale.ROOT);
        if (!VALID_ACTIVITY_TYPES.contains(activityType)) {
            throw new BusinessRuleException("Invalid activityType: " + request.getActivityType());
        }

        Short minutes = request.getMinutes();
        if (minutes == null || minutes < MIN_ENTRY_MINUTES || minutes > MAX_DAY_MINUTES || minutes % MINUTE_STEP != 0) {
            throw new BusinessRuleException("Minutes must be between 30 and 960 in steps of 30");
        }

        String description = request.getDescription() == null ? "" : request.getDescription().strip();
        if (description.length() < 3 || description.length() > 200) {
            throw new BusinessRuleException("Description must be between 3 and 200 characters");
        }

        String projectId = normalizeOptional(request.getProjectId());
        String taskId = normalizeOptional(request.getTaskId());
        String workStatus = normalizeOptional(request.getWorkStatus());
        if (workStatus != null) {
            workStatus = workStatus.toUpperCase(Locale.ROOT);
            if (!VALID_WORK_STATUSES.contains(workStatus)) {
                throw new BusinessRuleException("Invalid workStatus: " + request.getWorkStatus());
            }
        }

        if ("PROJECT_WORK".equals(activityType) && projectId == null) {
            throw new BusinessRuleException("projectId is required when activityType is PROJECT_WORK");
        }
        if (taskId != null && projectId == null) {
            throw new BusinessRuleException("projectId is required when taskId is provided");
        }
        if (workStatus != null && taskId == null) {
            throw new BusinessRuleException("taskId is required when workStatus is provided");
        }

        return new ValidatedEntry(activityType, projectId, taskId, minutes, workStatus, description);
    }

    private void validateEntryReferences(
            ValidatedEntry validated, String userId, boolean checkMembership, boolean checkAssignee) {
        String projectId = validated.projectId();
        String taskId = validated.taskId();
        String workStatus = validated.workStatus();

        if (checkMembership && projectId != null && !referenceRepository.isProjectAccessibleToUser(projectId, userId)) {
            throw new ResourceNotFoundException("Project", projectId);
        }
        if (taskId != null && (checkMembership || (checkAssignee && workStatus != null))) {
            TaskRef task = referenceRepository.findTaskById(taskId)
                    .orElseThrow(() -> new ResourceNotFoundException("Task", taskId));
            if (checkMembership && !Objects.equals(projectId, task.projectId())) {
                if (task.projectId() == null
                        || !referenceRepository.isProjectAccessibleToUser(task.projectId(), userId)) {
                    throw new ResourceNotFoundException("Task", taskId);
                }
                throw new BusinessRuleException("Task does not belong to the specified project");
            }
            if (checkAssignee && workStatus != null && !userId.equals(task.assigneeId())) {
                throw new BusinessRuleException("Only the task's assignee can update its status");
            }
        }
    }

    private TimesheetEntryResponse enrichSingleEntry(TimesheetEntry entry) {
        return enrichEntries(List.of(entry)).get(0);
    }

    private List<TimesheetEntryResponse> enrichEntries(List<TimesheetEntry> entries) {
        if (entries.isEmpty()) {
            return List.of();
        }
        Set<String> projectIds = new HashSet<>();
        Set<String> taskIds = new HashSet<>();
        for (TimesheetEntry e : entries) {
            if (e.getProjectId() != null) {
                projectIds.add(e.getProjectId());
            }
            if (e.getTaskId() != null) {
                taskIds.add(e.getTaskId());
            }
        }
        Map<String, String> projectNames = projectIds.isEmpty()
                ? Map.of()
                : referenceRepository.findProjectNamesByIds(projectIds);
        Map<String, String> taskTitles = taskIds.isEmpty()
                ? Map.of()
                : referenceRepository.findTaskTitlesByIds(taskIds);
        return entries.stream()
                .map(e -> toEntryResponse(
                        e,
                        e.getProjectId() != null ? projectNames.get(e.getProjectId()) : null,
                        e.getTaskId() != null ? taskTitles.get(e.getTaskId()) : null))
                .toList();
    }

    private static TimesheetEntryResponse toEntryResponse(TimesheetEntry e, String projectName, String taskTitle) {
        return new TimesheetEntryResponse(
                e.getId(),
                e.getTimesheetDayId(),
                e.getWorkDate(),
                e.getActivityType(),
                e.getProjectId(),
                projectName,
                e.getTaskId(),
                taskTitle,
                e.getMinutes(),
                e.getWorkStatus(),
                e.getDescription(),
                Boolean.TRUE.equals(e.getAutoAdded()),
                e.getCreatedAt(),
                e.getUpdatedAt());
    }

    private static TimesheetDayResponse toDayResponse(TimesheetDay day, List<TimesheetEntryResponse> entries) {
        int total = day.getTotalMinutes() != null ? day.getTotalMinutes() : 0;
        boolean belowTarget = total > 0 && total < AppConstants.DAILY_TARGET_MINUTES;
        boolean overTenHours = total > TEN_HOURS_MINUTES;
        return new TimesheetDayResponse(
                day.getId(),
                day.getUserId(),
                day.getWorkDate(),
                day.getStatus(),
                total,
                belowTarget,
                overTenHours,
                day.getBlockers(),
                day.getNextPlan(),
                day.getSummary(),
                day.getSubmittedAt(),
                day.getReviewerId(),
                day.getReviewedAt(),
                day.getReviewNote(),
                entries);
    }

    private static String normalizeOptional(String value) {
        if (value == null) {
            return null;
        }
        String stripped = value.strip();
        return stripped.isEmpty() ? null : stripped;
    }

    private record ValidatedEntry(
            String activityType,
            String projectId,
            String taskId,
            Short minutes,
            String workStatus,
            String description
    ) {
    }

    private record TaskAuditSnapshot(String status, String blockedReason, int version) {
    }
}

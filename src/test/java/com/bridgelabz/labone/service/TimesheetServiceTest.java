package com.bridgelabz.labone.service;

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
import com.bridgelabz.labone.service.impl.TimesheetServiceImpl;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.SimpleTransactionStatus;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TimesheetServiceTest {

    @Mock
    TimesheetDayRepository dayRepository;

    @Mock
    TimesheetEntryRepository entryRepository;

    @Mock
    TimesheetReferenceRepository referenceRepository;

    @Mock
    ScopeService scopeService;

    @Mock
    AuditService auditService;

    @Mock
    PlatformTransactionManager txManager;

    @Mock
    EntityManager entityManager;

    private Clock fixedClock;
    private TimesheetServiceImpl service;
    private ScopeContext seScope;
    private LocalDate thursday;

    @BeforeEach
    void setUp() {
        // 2026-12-10T10:00:00Z = 2026-12-10 15:30 IST (Thursday)
        fixedClock = Clock.fixed(Instant.parse("2026-12-10T10:00:00Z"), ZoneOffset.UTC);
        lenient().when(txManager.getTransaction(any(TransactionDefinition.class)))
                .thenReturn(new SimpleTransactionStatus());
        service = new TimesheetServiceImpl(
                dayRepository, entryRepository, referenceRepository,
                scopeService, auditService, fixedClock, txManager, entityManager);
        thursday = LocalDate.of(2026, 12, 10);

        seScope = new ScopeContext(
                "se-1", "SE", (short) 20, "OWN",
                Set.of("LOG_TIMESHEET", "UPDATE_TASK_STATUS"), null, null, false,
                Set.of("se-1"), Set.of(), Set.of());
        lenient().when(scopeService.currentScope()).thenReturn(seScope);
        lenient().when(referenceRepository.isLoggingDesignation("SE")).thenReturn(true);
    }

    @Test
    void nonLoggingDesignation_rejectedWith403() {
        ScopeContext ceoScope = new ScopeContext(
                "ceo-1", "CEO", (short) 100, "ORG", Set.of("VIEW_REPORTS"),
                null, null, true, Set.of(), Set.of(), Set.of());
        when(scopeService.currentScope()).thenReturn(ceoScope);
        when(referenceRepository.isLoggingDesignation("CEO")).thenReturn(false);

        assertThatThrownBy(() -> service.getMyWeek(thursday))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> service.addEntry(thursday, validMeetingRequest((short) 60)))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void sundayAndFutureIstDates_rejectedWith422() {
        LocalDate sunday = LocalDate.of(2026, 12, 6);
        LocalDate tomorrowIst = LocalDate.of(2026, 12, 11);

        assertThatThrownBy(() -> service.addEntry(sunday, validMeetingRequest((short) 60)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Sundays");

        assertThatThrownBy(() -> service.addEntry(tomorrowIst, validMeetingRequest((short) 60)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("future");
    }

    @Test
    void minutesValidation_acceptsValidStepsAndRejectsInvalidOrOver960() {
        for (short bad : new short[]{0, 15, 45, 990}) {
            assertThatThrownBy(() -> service.addEntry(thursday, validMeetingRequest(bad)))
                    .isInstanceOf(BusinessRuleException.class)
                    .hasMessageContaining("30 and 960");
        }

        TimesheetDay day = draftDay("day-1", thursday, 900);
        when(dayRepository.findForUpdateByUserIdAndWorkDate("se-1", thursday)).thenReturn(Optional.of(day));
        when(entryRepository.sumMinutesByTimesheetDayId("day-1")).thenReturn(900L);

        assertThatThrownBy(() -> service.addEntry(thursday, validMeetingRequest((short) 90)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("960");
    }

    @Test
    void addEntry_createsDraftDayWithLockAndSyncsAndAuditsTask() {
        AtomicReference<String> insertedId = new AtomicReference<>();
        doAnswer(inv -> {
            insertedId.set(inv.getArgument(0));
            return null;
        }).when(referenceRepository).insertDraftDayIfAbsent(any(), eq("se-1"), eq(thursday));

        when(dayRepository.findForUpdateByUserIdAndWorkDate("se-1", thursday))
                .thenReturn(Optional.empty())
                .thenAnswer(inv -> Optional.of(draftDay(insertedId.get(), thursday, 0)));
        when(entryRepository.sumMinutesByTimesheetDayId(any())).thenReturn(0L, 60L);
        when(referenceRepository.isProjectAccessibleToUser("proj-1", "se-1")).thenReturn(true);
        when(referenceRepository.findTaskById("task-1"))
                .thenReturn(Optional.of(new TaskRef("task-1", "proj-1", "se-1", "TODO")));
        when(referenceRepository.syncTaskStatusFromEntry("task-1", "COMPLETED", "Implemented endpoints", "se-1"))
                .thenReturn(Optional.of(new TaskStatusChange(
                        "task-1", "Build API", "TODO", "IN_REVIEW", null, null, 0, 1)));
        when(referenceRepository.findProjectNamesByIds(Set.of("proj-1"))).thenReturn(Map.of("proj-1", "LabOne"));
        when(referenceRepository.findTaskTitlesByIds(Set.of("task-1"))).thenReturn(Map.of("task-1", "Build API"));
        when(entryRepository.saveAndFlush(any(TimesheetEntry.class))).thenAnswer(inv -> {
            TimesheetEntry e = inv.getArgument(0);
            e.setId("entry-1");
            return e;
        });

        TimesheetEntryRequest req = new TimesheetEntryRequest();
        req.setActivityType("PROJECT_WORK");
        req.setProjectId("proj-1");
        req.setTaskId("task-1");
        req.setMinutes((short) 60);
        req.setWorkStatus("COMPLETED");
        req.setDescription("Implemented endpoints");

        TimesheetEntryResponse res = service.addEntry(thursday, req);

        assertThat(res.id()).isEqualTo("entry-1");
        assertThat(res.timesheetDayId()).isEqualTo(insertedId.get());
        assertThat(res.projectName()).isEqualTo("LabOne");
        assertThat(res.taskTitle()).isEqualTo("Build API");
        verify(referenceRepository).insertDraftDayIfAbsent(eq(insertedId.get()), eq("se-1"), eq(thursday));
        verify(dayRepository, times(3)).findForUpdateByUserIdAndWorkDate("se-1", thursday);
        verify(auditService).log(eq("CREATE"), eq("timesheet_day"), eq(insertedId.get()), eq("se-1"),
                any(), eq(null), any());
        verify(auditService).log(eq("UPDATE"), eq("task"), eq("task-1"), eq("se-1"), any(), any(), any());
        verify(auditService).log(eq("CREATE"), eq("timesheet_entry"), eq("entry-1"), eq("se-1"), any(), eq(null), any());
    }

    @Test
    void nonMemberProjectAccess_returns404AndNonAssigneeWithWorkStatusReturns422() {
        TimesheetEntryRequest nonMemberReq = validMeetingRequest((short) 60);
        nonMemberReq.setActivityType("PROJECT_WORK");
        nonMemberReq.setProjectId("other-proj");
        when(referenceRepository.isProjectAccessibleToUser("other-proj", "se-1")).thenReturn(false);

        assertThatThrownBy(() -> service.addEntry(thursday, nonMemberReq))
                .isInstanceOf(ResourceNotFoundException.class);

        TimesheetEntryRequest nonAssigneeReq = validMeetingRequest((short) 60);
        nonAssigneeReq.setActivityType("PROJECT_WORK");
        nonAssigneeReq.setProjectId("proj-1");
        nonAssigneeReq.setTaskId("task-other");
        nonAssigneeReq.setWorkStatus("BLOCKED");
        when(referenceRepository.isProjectAccessibleToUser("proj-1", "se-1")).thenReturn(true);
        when(referenceRepository.findTaskById("task-other"))
                .thenReturn(Optional.of(new TaskRef("task-other", "proj-1", "se-2", "TODO")));

        assertThatThrownBy(() -> service.addEntry(thursday, nonAssigneeReq))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("assignee");
    }

    @Test
    void projectMemberWithoutWorkStatus_logsTimeOnOtherEngineersTaskWithoutChangingTask() {
        TimesheetDay day = draftDay("day-1", thursday, 0);
        when(dayRepository.findForUpdateByUserIdAndWorkDate("se-1", thursday)).thenReturn(Optional.of(day));
        when(entryRepository.sumMinutesByTimesheetDayId("day-1")).thenReturn(0L, 60L);
        when(referenceRepository.isProjectAccessibleToUser("proj-1", "se-1")).thenReturn(true);
        when(referenceRepository.findTaskById("task-other"))
                .thenReturn(Optional.of(new TaskRef("task-other", "proj-1", "se-2", "TODO")));
        when(referenceRepository.findProjectNamesByIds(Set.of("proj-1"))).thenReturn(Map.of("proj-1", "LabOne"));
        when(referenceRepository.findTaskTitlesByIds(Set.of("task-other"))).thenReturn(Map.of("task-other", "Other Task"));
        when(entryRepository.saveAndFlush(any(TimesheetEntry.class))).thenAnswer(inv -> {
            TimesheetEntry e = inv.getArgument(0);
            e.setId("entry-help");
            return e;
        });

        TimesheetEntryRequest helpReq = validMeetingRequest((short) 60);
        helpReq.setActivityType("PROJECT_WORK");
        helpReq.setProjectId("proj-1");
        helpReq.setTaskId("task-other");

        TimesheetEntryResponse res = service.addEntry(thursday, helpReq);

        assertThat(res.id()).isEqualTo("entry-help");
        verify(referenceRepository, never()).syncTaskStatusFromEntry(any(), any(), any(), any());
    }

    @Test
    void entryFieldConstraints_enforceProjectTaskAndWorkStatusRules() {
        TimesheetEntryRequest noProj = validMeetingRequest((short) 60);
        noProj.setActivityType("PROJECT_WORK");
        assertThatThrownBy(() -> service.addEntry(thursday, noProj))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("projectId");

        TimesheetEntryRequest taskWithoutProj = validMeetingRequest((short) 60);
        taskWithoutProj.setTaskId("task-1");
        assertThatThrownBy(() -> service.addEntry(thursday, taskWithoutProj))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("projectId");

        TimesheetEntryRequest statusWithoutTask = validMeetingRequest((short) 60);
        statusWithoutTask.setWorkStatus("IN_PROGRESS");
        assertThatThrownBy(() -> service.addEntry(thursday, statusWithoutTask))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("taskId");

        TimesheetEntryRequest inaccessibleProjectTask = validMeetingRequest((short) 60);
        inaccessibleProjectTask.setActivityType("PROJECT_WORK");
        inaccessibleProjectTask.setProjectId("proj-1");
        inaccessibleProjectTask.setTaskId("task-hidden");
        when(referenceRepository.isProjectAccessibleToUser("proj-1", "se-1")).thenReturn(true);
        when(referenceRepository.isProjectAccessibleToUser("proj-hidden", "se-1")).thenReturn(false);
        when(referenceRepository.findTaskById("task-hidden"))
                .thenReturn(Optional.of(new TaskRef("task-hidden", "proj-hidden", "se-2", "TODO")));
        assertThatThrownBy(() -> service.addEntry(thursday, inaccessibleProjectTask))
                .isInstanceOf(ResourceNotFoundException.class);

        TimesheetEntryRequest wrongProjectTask = validMeetingRequest((short) 60);
        wrongProjectTask.setActivityType("PROJECT_WORK");
        wrongProjectTask.setProjectId("proj-1");
        wrongProjectTask.setTaskId("task-1");
        when(referenceRepository.isProjectAccessibleToUser("proj-2", "se-1")).thenReturn(true);
        when(referenceRepository.findTaskById("task-1"))
                .thenReturn(Optional.of(new TaskRef("task-1", "proj-2", "se-1", "TODO")));
        assertThatThrownBy(() -> service.addEntry(thursday, wrongProjectTask))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("does not belong");
    }

    @Test
    void lockedDayStatuses_rejectAddUpdateAndDeleteWith409() {
        for (String lockedStatus : List.of("SUBMITTED", "APPROVED", "AUTO_WRITTEN")) {
            TimesheetDay lockedDay = draftDay("day-1", thursday, 420);
            lockedDay.setStatus(lockedStatus);

            when(dayRepository.findForUpdateByUserIdAndWorkDate("se-1", thursday)).thenReturn(Optional.of(lockedDay));
            assertThatThrownBy(() -> service.addEntry(thursday, validMeetingRequest((short) 60)))
                    .isInstanceOf(ConflictException.class);

            TimesheetEntry entry = existingEntry("entry-1", "day-1", "se-1", (short) 60);
            when(entryRepository.findById("entry-1")).thenReturn(Optional.of(entry));
            when(dayRepository.findForUpdateById("day-1")).thenReturn(Optional.of(lockedDay));

            assertThatThrownBy(() -> service.updateEntry("entry-1", validMeetingRequest((short) 60)))
                    .isInstanceOf(ConflictException.class);
            assertThatThrownBy(() -> service.deleteEntry("entry-1"))
                    .isInstanceOf(ConflictException.class);
        }
    }

    @Test
    void updateEntry_typoEditWithUnchangedTaskAndWorkStatus_doesNotReSyncTask() {
        TimesheetDay draft = draftDay("day-1", thursday, 120);
        TimesheetEntry existing = existingEntry("entry-1", "day-1", "se-1", (short) 120);
        existing.setActivityType("PROJECT_WORK");
        existing.setProjectId("proj-1");
        existing.setTaskId("task-1");
        existing.setWorkStatus("COMPLETED");

        when(entryRepository.findById("entry-1")).thenReturn(Optional.of(existing));
        when(dayRepository.findForUpdateById("day-1")).thenReturn(Optional.of(draft));
        when(entryRepository.sumMinutesByTimesheetDayId("day-1")).thenReturn(120L, 120L);
        when(referenceRepository.findProjectNamesByIds(Set.of("proj-1"))).thenReturn(Map.of("proj-1", "LabOne"));
        when(referenceRepository.findTaskTitlesByIds(Set.of("task-1"))).thenReturn(Map.of("task-1", "Build API"));
        when(entryRepository.saveAndFlush(any(TimesheetEntry.class))).thenAnswer(inv -> inv.getArgument(0));

        TimesheetEntryRequest typoFix = new TimesheetEntryRequest();
        typoFix.setActivityType("PROJECT_WORK");
        typoFix.setProjectId("proj-1");
        typoFix.setTaskId("task-1");
        typoFix.setMinutes((short) 120);
        typoFix.setWorkStatus("COMPLETED");
        typoFix.setDescription("Fixed typo in description");

        TimesheetEntryResponse res = service.updateEntry("entry-1", typoFix);

        assertThat(res.description()).isEqualTo("Fixed typo in description");
        verify(referenceRepository, never()).isProjectAccessibleToUser(any(), any());
        verify(referenceRepository, never()).findTaskById(any());
        verify(referenceRepository, never()).syncTaskStatusFromEntry(any(), any(), any(), any());
    }

    @Test
    void updateEntry_returnedDay_changingWorkStatusAfterReassignment_throws422() {
        TimesheetDay returned = draftDay("day-1", thursday, 120);
        returned.setStatus("RETURNED");
        TimesheetEntry existing = existingEntry("entry-1", "day-1", "se-1", (short) 120);
        existing.setActivityType("PROJECT_WORK");
        existing.setProjectId("proj-1");
        existing.setTaskId("task-1");
        existing.setWorkStatus("IN_PROGRESS");

        when(entryRepository.findById("entry-1")).thenReturn(Optional.of(existing));
        when(dayRepository.findForUpdateById("day-1")).thenReturn(Optional.of(returned));
        when(referenceRepository.findTaskById("task-1"))
                .thenReturn(Optional.of(new TaskRef("task-1", "proj-1", "se-2", "IN_PROGRESS")));

        TimesheetEntryRequest statusChange = new TimesheetEntryRequest();
        statusChange.setActivityType("PROJECT_WORK");
        statusChange.setProjectId("proj-1");
        statusChange.setTaskId("task-1");
        statusChange.setMinutes((short) 120);
        statusChange.setWorkStatus("COMPLETED");
        statusChange.setDescription("Attempted status change after reassignment");

        assertThatThrownBy(() -> service.updateEntry("entry-1", statusChange))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("assignee");
        verify(referenceRepository, never()).isProjectAccessibleToUser(any(), any());
    }

    @Test
    void deleteAndUpdate_whenRefreshThrowsEntityNotFoundException_return404() {
        TimesheetDay draft = draftDay("day-1", thursday, 60);
        TimesheetEntry entry = existingEntry("entry-gone", "day-1", "se-1", (short) 60);
        when(entryRepository.findById("entry-gone")).thenReturn(Optional.of(entry));
        when(dayRepository.findForUpdateById("day-1")).thenReturn(Optional.of(draft));
        doThrow(new EntityNotFoundException("Row already deleted")).when(entityManager).refresh(entry);

        assertThatThrownBy(() -> service.deleteEntry("entry-gone"))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.updateEntry("entry-gone", validMeetingRequest((short) 60)))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void constructor_requiresTransactionManagerAndEntityManager() {
        assertThatThrownBy(() -> new TimesheetServiceImpl(
                dayRepository, entryRepository, referenceRepository,
                scopeService, auditService, fixedClock, null, entityManager))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new TimesheetServiceImpl(
                dayRepository, entryRepository, referenceRepository,
                scopeService, auditService, fixedClock, txManager, null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void returnedDay_allowsUpdateAndDeleteAndRecalculatesTotal() {
        TimesheetDay returnedDay = draftDay("day-1", thursday, 120);
        returnedDay.setStatus("RETURNED");
        TimesheetEntry entry = existingEntry("entry-1", "day-1", "se-1", (short) 120);

        when(entryRepository.findById("entry-1")).thenReturn(Optional.of(entry));
        when(dayRepository.findForUpdateById("day-1")).thenReturn(Optional.of(returnedDay));
        when(entryRepository.sumMinutesByTimesheetDayId("day-1")).thenReturn(120L, 180L, 0L);
        when(entryRepository.saveAndFlush(any(TimesheetEntry.class))).thenAnswer(inv -> inv.getArgument(0));

        TimesheetEntryResponse updated = service.updateEntry("entry-1", validMeetingRequest((short) 180));
        assertThat(updated.minutes()).isEqualTo((short) 180);

        service.deleteEntry("entry-1");
        verify(entryRepository).delete(entry);
        assertThat(returnedDay.getTotalMinutes()).isEqualTo(0);
    }

    @Test
    void crossUserEntryAccess_returns404() {
        TimesheetEntry otherEntry = existingEntry("entry-9", "day-9", "other-user", (short) 60);
        when(entryRepository.findById("entry-9")).thenReturn(Optional.of(otherEntry));

        assertThatThrownBy(() -> service.updateEntry("entry-9", validMeetingRequest((short) 60)))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.deleteEntry("entry-9"))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void submitDay_clearsOldReviewPreservesInBeforeSnapshotAndIncludesEntriesInBothSnapshots() {
        when(dayRepository.findForUpdateByUserIdAndWorkDate("se-1", thursday)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.submitDay(thursday, new TimesheetSubmitRequest()))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("empty");

        TimesheetDay submitted = draftDay("day-1", thursday, 420);
        submitted.setStatus("SUBMITTED");
        when(dayRepository.findForUpdateByUserIdAndWorkDate("se-1", thursday)).thenReturn(Optional.of(submitted));
        assertThatThrownBy(() -> service.submitDay(thursday, new TimesheetSubmitRequest()))
                .isInstanceOf(ConflictException.class);

        TimesheetDay returned = draftDay("day-1", thursday, 420);
        returned.setStatus("RETURNED");
        returned.setReviewerId("mgr-1");
        returned.setReviewedAt(Instant.parse("2026-12-09T18:00:00Z"));
        returned.setReviewNote("Add more detail");

        TimesheetEntry e = existingEntry("entry-1", "day-1", "se-1", (short) 420);
        when(dayRepository.findForUpdateByUserIdAndWorkDate("se-1", thursday)).thenReturn(Optional.of(returned));
        when(entryRepository.findByTimesheetDayIdOrderByCreatedAtAsc("day-1")).thenReturn(List.of(e));
        when(entryRepository.sumMinutesByTimesheetDayId("day-1")).thenReturn(420L);
        when(dayRepository.save(any(TimesheetDay.class))).thenAnswer(inv -> inv.getArgument(0));

        TimesheetSubmitRequest submitReq = new TimesheetSubmitRequest();
        submitReq.setBlockers("None");
        submitReq.setNextPlan("Finish tests");
        TimesheetDayResponse result = service.submitDay(thursday, submitReq);

        assertThat(result.status()).isEqualTo("SUBMITTED");
        assertThat(result.reviewerId()).isNull();
        assertThat(result.reviewedAt()).isNull();
        assertThat(result.reviewNote()).isNull();
        assertThat(result.entries()).hasSize(1);

        ArgumentCaptor<Object> beforeCaptor = ArgumentCaptor.forClass(Object.class);
        ArgumentCaptor<Object> afterCaptor = ArgumentCaptor.forClass(Object.class);
        verify(auditService).log(
                eq("SUBMIT"), eq("timesheet_day"), eq("day-1"), eq("se-1"),
                any(), beforeCaptor.capture(), afterCaptor.capture());

        TimesheetDayResponse beforeSnap = (TimesheetDayResponse) beforeCaptor.getValue();
        TimesheetDayResponse afterSnap = (TimesheetDayResponse) afterCaptor.getValue();
        assertThat(beforeSnap.entries()).hasSize(1);
        assertThat(beforeSnap.reviewNote()).isEqualTo("Add more detail");
        assertThat(afterSnap.entries()).hasSize(1);
        assertThat(afterSnap.reviewNote()).isNull();
    }

    @Test
    void getMyWeek_computesThresholdFlagsForMonToSat() {
        LocalDate monday = LocalDate.of(2026, 12, 7);
        LocalDate tuesday = LocalDate.of(2026, 12, 8);
        LocalDate wednesday = LocalDate.of(2026, 12, 9);

        TimesheetDay d1 = draftDay("d1", monday, 360);
        TimesheetDay d2 = draftDay("d2", tuesday, 480);
        TimesheetDay d3 = draftDay("d3", wednesday, 660);

        when(dayRepository.findByUserIdAndWorkDateBetweenOrderByWorkDateAsc(
                "se-1", monday, LocalDate.of(2026, 12, 12)))
                .thenReturn(List.of(d1, d2, d3));
        when(entryRepository.findByTimesheetDayIdInOrderByWorkDateAscCreatedAtAsc(List.of("d1", "d2", "d3")))
                .thenReturn(List.of());

        TimesheetWeekResponse week = service.getMyWeek(thursday);

        assertThat(week.weekStart()).isEqualTo(monday);
        assertThat(week.weekEnd()).isEqualTo(LocalDate.of(2026, 12, 12));
        assertThat(week.totalWeekMinutes()).isEqualTo(1500);
        assertThat(week.days()).hasSize(6);
        assertThat(week.days().get(0).belowTargetFlag()).isTrue();
        assertThat(week.days().get(0).overTenHoursFlag()).isFalse();
        assertThat(week.days().get(1).belowTargetFlag()).isFalse();
        assertThat(week.days().get(1).overTenHoursFlag()).isFalse();
        assertThat(week.days().get(2).belowTargetFlag()).isFalse();
        assertThat(week.days().get(2).overTenHoursFlag()).isTrue();
    }

    @Test
    void addEntry_withoutProjectOrTask_handlesNullIdsSafelyWithImmutableMaps() {
        TimesheetDay newDay = draftDay("day-1", thursday, 0);
        when(dayRepository.findForUpdateByUserIdAndWorkDate("se-1", thursday))
                .thenReturn(Optional.of(newDay));
        when(entryRepository.sumMinutesByTimesheetDayId("day-1")).thenReturn(0L, 120L);
        when(entryRepository.saveAndFlush(any(TimesheetEntry.class))).thenAnswer(inv -> {
            TimesheetEntry e = inv.getArgument(0);
            e.setId("entry-meeting");
            return e;
        });

        TimesheetEntryResponse res = service.addEntry(thursday, validMeetingRequest((short) 120));

        assertThat(res.id()).isEqualTo("entry-meeting");
        assertThat(res.projectId()).isNull();
        assertThat(res.projectName()).isNull();
        assertThat(res.taskId()).isNull();
        assertThat(res.taskTitle()).isNull();
    }

    @Test
    void addEntry_withTransactionManager_usesReadCommittedAndAuditsWinningDayCreator() {
        PlatformTransactionManager verifyingTxManager = mock(PlatformTransactionManager.class);
        when(verifyingTxManager.getTransaction(any(TransactionDefinition.class)))
                .thenAnswer(inv -> {
                    TransactionDefinition def = inv.getArgument(0);
                    assertThat(def.getIsolationLevel()).isEqualTo(TransactionDefinition.ISOLATION_READ_COMMITTED);
                    return new SimpleTransactionStatus();
                });

        TimesheetServiceImpl txService = new TimesheetServiceImpl(
                dayRepository, entryRepository, referenceRepository,
                scopeService, auditService, fixedClock, verifyingTxManager, entityManager);

        AtomicReference<String> insertedId = new AtomicReference<>();
        doAnswer(inv -> {
            insertedId.set(inv.getArgument(0));
            return null;
        }).when(referenceRepository).insertDraftDayIfAbsent(any(), eq("se-1"), eq(thursday));

        when(dayRepository.findForUpdateByUserIdAndWorkDate("se-1", thursday))
                .thenReturn(Optional.empty())
                .thenAnswer(inv -> Optional.of(draftDay(insertedId.get(), thursday, 0)));
        when(entryRepository.sumMinutesByTimesheetDayId(any())).thenReturn(0L, 60L);
        when(entryRepository.saveAndFlush(any(TimesheetEntry.class))).thenAnswer(inv -> {
            TimesheetEntry e = inv.getArgument(0);
            e.setId("entry-tx-1");
            return e;
        });

        TimesheetEntryResponse res = txService.addEntry(thursday, validMeetingRequest((short) 60));

        assertThat(res.id()).isEqualTo("entry-tx-1");
        assertThat(res.timesheetDayId()).isEqualTo(insertedId.get());
        verify(verifyingTxManager, times(3)).getTransaction(any(TransactionDefinition.class));
        verify(verifyingTxManager, times(3)).commit(any());
        verify(auditService).log(eq("CREATE"), eq("timesheet_day"), eq(insertedId.get()), eq("se-1"),
                any(), eq(null), any());
        verify(auditService).log(eq("CREATE"), eq("timesheet_entry"), eq("entry-tx-1"), eq("se-1"),
                any(), eq(null), any());
    }

    @Test
    void addEntry_whenConcurrentCreatorWinsDayInsert_recoversFromDuplicateKeyWithoutDuplicateAudit() {
        TimesheetDay winnerDay = draftDay("winner-day-id", thursday, 300);
        when(dayRepository.findForUpdateByUserIdAndWorkDate("se-1", thursday))
                .thenReturn(Optional.empty(), Optional.of(winnerDay));
        doThrow(new DuplicateKeyException("uq_timesheet_day"))
                .when(referenceRepository).insertDraftDayIfAbsent(any(), eq("se-1"), eq(thursday));
        when(entryRepository.sumMinutesByTimesheetDayId("winner-day-id")).thenReturn(300L, 600L);
        when(entryRepository.saveAndFlush(any(TimesheetEntry.class))).thenAnswer(inv -> {
            TimesheetEntry e = inv.getArgument(0);
            e.setId("entry-loser");
            return e;
        });

        TimesheetEntryResponse res = service.addEntry(thursday, validMeetingRequest((short) 300));

        assertThat(res.id()).isEqualTo("entry-loser");
        assertThat(res.timesheetDayId()).isEqualTo("winner-day-id");
        verify(auditService, never()).log(eq("CREATE"), eq("timesheet_day"), any(), any(), any(), any(), any());
        verify(auditService).log(eq("CREATE"), eq("timesheet_entry"), eq("entry-loser"), eq("se-1"),
                any(), eq(null), any());
    }

    private static TimesheetEntryRequest validMeetingRequest(short minutes) {
        TimesheetEntryRequest req = new TimesheetEntryRequest();
        req.setActivityType("MEETING");
        req.setMinutes(minutes);
        req.setDescription("Daily standup sync");
        return req;
    }

    private static TimesheetDay draftDay(String id, LocalDate date, int totalMinutes) {
        TimesheetDay d = new TimesheetDay();
        d.setId(id);
        d.setUserId("se-1");
        d.setWorkDate(date);
        d.setStatus("DRAFT");
        d.setTotalMinutes(totalMinutes);
        return d;
    }

    private static TimesheetEntry existingEntry(String id, String dayId, String userId, short minutes) {
        TimesheetEntry e = new TimesheetEntry();
        e.setId(id);
        e.setTimesheetDayId(dayId);
        e.setUserId(userId);
        e.setWorkDate(LocalDate.of(2026, 12, 10));
        e.setActivityType("MEETING");
        e.setMinutes(minutes);
        e.setDescription("Standup");
        return e;
    }
}

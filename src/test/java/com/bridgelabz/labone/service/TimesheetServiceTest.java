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
import com.bridgelabz.labone.service.impl.TimesheetServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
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

    private TimesheetServiceImpl service;
    private ScopeContext seScope;
    private LocalDate thursday;

    @BeforeEach
    void setUp() {
        // 2026-12-10T10:00:00Z = 2026-12-10 15:30 IST (Thursday)
        Clock fixedClock = Clock.fixed(Instant.parse("2026-12-10T10:00:00Z"), ZoneOffset.UTC);
        service = new TimesheetServiceImpl(
                dayRepository, entryRepository, referenceRepository, scopeService, auditService, fixedClock);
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
    void addEntry_createsDraftDayWithPessimisticLockAndSyncsTask() {
        TimesheetDay newDay = draftDay("day-1", thursday, 0);
        when(dayRepository.findForUpdateByUserIdAndWorkDate("se-1", thursday)).thenReturn(Optional.empty());
        when(dayRepository.saveAndFlush(any(TimesheetDay.class))).thenReturn(newDay);
        when(entryRepository.sumMinutesByTimesheetDayId("day-1")).thenReturn(0L, 60L);
        when(referenceRepository.existsProjectById("proj-1")).thenReturn(true);
        when(referenceRepository.findTaskById("task-1")).thenReturn(Optional.of(new TaskRef("task-1", "proj-1", "TODO")));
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
        assertThat(res.projectName()).isEqualTo("LabOne");
        assertThat(res.taskTitle()).isEqualTo("Build API");
        verify(dayRepository).findForUpdateByUserIdAndWorkDate("se-1", thursday);
        verify(referenceRepository).syncTaskStatusFromEntry("task-1", "COMPLETED", "Implemented endpoints", "se-1");
        verify(auditService).log(eq("CREATE"), eq("timesheet_entry"), eq("entry-1"), eq("se-1"), any(), eq(null), any());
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

        TimesheetEntryRequest wrongProjectTask = validMeetingRequest((short) 60);
        wrongProjectTask.setActivityType("PROJECT_WORK");
        wrongProjectTask.setProjectId("proj-1");
        wrongProjectTask.setTaskId("task-1");
        when(referenceRepository.existsProjectById("proj-1")).thenReturn(true);
        when(referenceRepository.findTaskById("task-1")).thenReturn(Optional.of(new TaskRef("task-1", "proj-2", "TODO")));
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
    void submitDay_rejectsEmptyOrAlreadySubmitted_andSucceedsWithAudit() {
        when(dayRepository.findForUpdateByUserIdAndWorkDate("se-1", thursday)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.submitDay(thursday, new TimesheetSubmitRequest()))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("empty");

        TimesheetDay submitted = draftDay("day-1", thursday, 420);
        submitted.setStatus("SUBMITTED");
        when(dayRepository.findForUpdateByUserIdAndWorkDate("se-1", thursday)).thenReturn(Optional.of(submitted));
        assertThatThrownBy(() -> service.submitDay(thursday, new TimesheetSubmitRequest()))
                .isInstanceOf(ConflictException.class);

        TimesheetDay draft = draftDay("day-1", thursday, 420);
        TimesheetEntry e = existingEntry("entry-1", "day-1", "se-1", (short) 420);
        when(dayRepository.findForUpdateByUserIdAndWorkDate("se-1", thursday)).thenReturn(Optional.of(draft));
        when(entryRepository.findByTimesheetDayIdOrderByCreatedAtAsc("day-1")).thenReturn(List.of(e));
        when(entryRepository.sumMinutesByTimesheetDayId("day-1")).thenReturn(420L);
        when(dayRepository.save(any(TimesheetDay.class))).thenAnswer(inv -> inv.getArgument(0));

        TimesheetSubmitRequest submitReq = new TimesheetSubmitRequest();
        submitReq.setBlockers("None");
        submitReq.setNextPlan("Finish tests");
        TimesheetDayResponse result = service.submitDay(thursday, submitReq);

        assertThat(result.status()).isEqualTo("SUBMITTED");
        assertThat(result.belowTargetFlag()).isFalse();
        assertThat(result.overTenHoursFlag()).isFalse();
        assertThat(result.blockers()).isEqualTo("None");
        assertThat(result.nextPlan()).isEqualTo("Finish tests");
        verify(auditService).log(eq("SUBMIT"), eq("timesheet_day"), eq("day-1"), eq("se-1"), any(), any(), any());
    }

    @Test
    void getMyWeek_computesThresholdFlagsForMonToSat() {
        LocalDate monday = LocalDate.of(2026, 12, 7);
        LocalDate tuesday = LocalDate.of(2026, 12, 8);
        LocalDate wednesday = LocalDate.of(2026, 12, 9);

        TimesheetDay d1 = draftDay("d1", monday, 360);    // < 420 -> belowTargetFlag
        TimesheetDay d2 = draftDay("d2", tuesday, 480);   // 420..600 -> both false
        TimesheetDay d3 = draftDay("d3", wednesday, 660); // > 600 -> overTenHoursFlag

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
        when(dayRepository.findForUpdateByUserIdAndWorkDate("se-1", thursday)).thenReturn(Optional.empty());
        when(dayRepository.saveAndFlush(any(TimesheetDay.class))).thenReturn(newDay);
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

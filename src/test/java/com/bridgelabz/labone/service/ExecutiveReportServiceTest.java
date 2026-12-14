package com.bridgelabz.labone.service;

import com.bridgelabz.labone.dto.response.ScopeContext;
import com.bridgelabz.labone.dto.response.reports.EngineerWorkloadResponse;
import com.bridgelabz.labone.dto.response.reports.ExecutiveHeadcountResponse;
import com.bridgelabz.labone.dto.response.reports.ExecutiveHeadcountResponse.CoeLabCount;
import com.bridgelabz.labone.dto.response.reports.ExecutiveHeadcountResponse.LocationCount;
import com.bridgelabz.labone.dto.response.reports.ExecutiveKpiResponse;
import com.bridgelabz.labone.dto.response.reports.HeadcountEmployeeItemResponse;
import com.bridgelabz.labone.exception.BusinessRuleException;
import com.bridgelabz.labone.exception.ResourceNotFoundException;
import com.bridgelabz.labone.repository.ExecutiveReportRepository;
import com.bridgelabz.labone.repository.ExecutiveReportRepository.CoeCountRow;
import com.bridgelabz.labone.repository.ExecutiveReportRepository.DesignationRef;
import com.bridgelabz.labone.repository.ExecutiveReportRepository.LocationCountRow;
import com.bridgelabz.labone.repository.ExecutiveReportRepository.MatrixCellRow;
import com.bridgelabz.labone.repository.ExecutiveReportRepository.TaskKpiSummary;
import com.bridgelabz.labone.repository.ExecutiveReportRepository.WorkloadKpiSummary;
import com.bridgelabz.labone.service.impl.ExecutiveReportServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.core.PropertyReferenceException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ExecutiveReportServiceTest {

    @Mock
    ExecutiveReportRepository repository;

    @Mock
    ScopeService scopeService;

    private ExecutiveReportServiceImpl service;
    private ScopeContext ceoScope;
    private ScopeContext ctoScope;

    @BeforeEach
    void setUp() {
        // 2026-12-10T10:00:00Z = 2026-12-10 15:30 IST (Thursday, before 19:30 IST cut-off)
        Clock fixedClock = Clock.fixed(Instant.parse("2026-12-10T10:00:00Z"), ZoneOffset.UTC);
        service = new ExecutiveReportServiceImpl(repository, scopeService, fixedClock);

        ceoScope = new ScopeContext(
                "ceo-1", "CEO", (short) 100, "ORG",
                Set.of("VIEW_REPORTS", "MANAGE_PEOPLE"), null, null, true, Set.of(), Set.of(), Set.of());
        ctoScope = new ScopeContext(
                "cto-1", "CTO", (short) 90, "BELOW_CTO",
                Set.of("VIEW_REPORTS", "MANAGE_COE_LABS"), null, null, false,
                Set.of("cto-1", "se-1"), Set.of(), Set.of());

        lenient().when(scopeService.currentScope()).thenReturn(ceoScope);
        lenient().when(scopeService.hasPermission(any(ScopeContext.class), any()))
                .thenAnswer(inv -> {
                    ScopeContext s = inv.getArgument(0);
                    String perm = inv.getArgument(1);
                    return s != null && s.permissions().contains(perm);
                });
    }

    @Test
    void getHeadcount_buildsCardsLocationPillsAllAndNoneAndMatrixOrderedByRankDesc() {
        when(repository.findAllCoeLabsOrdered()).thenReturn(List.of(
                new CoeLabCount("coe-1", "SRM-COE", "SRM CoE", "SRM-COE", "Chennai", 0L),
                new CoeLabCount("coe-2", "GLA-COE", "GLA CoE", "GLA-COE", "Mathura", 0L)
        ));
        when(repository.findAllLocationsOrdered()).thenReturn(List.of(
                new LocationCount("loc-blr", "BLR-LAB", "Bangalore", 0L, false),
                new LocationCount("loc-chn", "SRM-COE", "Chennai", 0L, false)
        ));
        when(repository.findAllDesignationsOrdered()).thenReturn(List.of(
                new DesignationRef("CEO", "Chief Executive Officer", (short) 100),
                new DesignationRef("SE", "Software Engineer", (short) 20)
        ));
        when(repository.countActiveUsersByCoeLab(true, Set.of(), null, null, null)).thenReturn(List.of(
                new CoeCountRow("SRM-COE", 3L),
                new CoeCountRow(null, 2L)
        ));
        when(repository.countActiveUsersByLocation(true, Set.of(), null, null)).thenReturn(List.of(
                new LocationCountRow(null, 1L),
                new LocationCountRow("BLR-LAB", 1L),
                new LocationCountRow("SRM-COE", 3L)
        ));
        when(repository.countDesignationCoeMatrix(true, Set.of(), null, null, null)).thenReturn(List.of(
                new MatrixCellRow("CEO", null, 1L),
                new MatrixCellRow("SE", "SRM-COE", 3L),
                new MatrixCellRow("SE", null, 1L)
        ));

        ExecutiveHeadcountResponse result = service.getHeadcount(null, null, null);

        assertThat(result.employeesOverall()).isEqualTo(5L);
        assertThat(result.outsideCoesCount()).isEqualTo(2L);
        assertThat(result.coeLabCounts()).extracting(CoeLabCount::coeCode, CoeLabCount::count)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple("SRM-COE", 3L),
                        org.assertj.core.groups.Tuple.tuple("GLA-COE", 0L)
                );
        assertThat(result.locationCounts()).hasSize(4);
        assertThat(result.locationCounts().get(0).locationCode()).isEqualTo("ALL");
        assertThat(result.locationCounts().get(0).allLocations()).isTrue();
        assertThat(result.locationCounts().get(0).count()).isEqualTo(5L);
        assertThat(result.locationCounts().get(3).locationCode()).isEqualTo("NONE");
        assertThat(result.locationCounts().get(3).allLocations()).isFalse();
        assertThat(result.locationCounts().get(3).count()).isEqualTo(1L);
        assertThat(result.designationMatrix()).hasSize(2);
        assertThat(result.designationMatrix().get(0).designationCode()).isEqualTo("CEO");
        assertThat(result.designationMatrix().get(1).total()).isEqualTo(4L);
        assertThat(result.columnTotals().overallTotal()).isEqualTo(5L);
    }

    @Test
    void getHeadcount_nonExecutiveRole_throwsAccessDenied() {
        ScopeContext seScope = new ScopeContext(
                "se-1", "SE", (short) 20, "OWN", Set.of("VIEW_REPORTS"),
                null, null, false, Set.of("se-1"), Set.of(), Set.of());
        when(scopeService.currentScope()).thenReturn(seScope);

        assertThatThrownBy(() -> service.getHeadcount(null, null, null))
                .isInstanceOf(AccessDeniedException.class);
        verifyNoInteractions(repository);
    }

    @Test
    void getHeadcount_unknownLocationCode_throwsResourceNotFound() {
        when(repository.existsLocationByCode("UNKNOWN")).thenReturn(false);

        assertThatThrownBy(() -> service.getHeadcount("unknown", null, null))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void getHeadcount_unknownCoeCode_throwsResourceNotFound() {
        when(repository.existsCoeLabByCode("BAD-COE")).thenReturn(false);

        assertThatThrownBy(() -> service.getHeadcount(null, "bad-coe", null))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void getHeadcount_conflictingOutsideCoeAndCoeCode_throwsBusinessRule() {
        when(repository.existsCoeLabByCode("SRM-COE")).thenReturn(true);

        assertThatThrownBy(() -> service.getHeadcount(null, "SRM-COE", true))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("outsideCoe");
    }

    @Test
    void getHeadcountEmployees_ctoRequestingCeoDesignation_throwsResourceNotFound() {
        when(scopeService.currentScope()).thenReturn(ctoScope);
        when(repository.findDesignationRankByCode("CEO")).thenReturn(Optional.of((short) 100));

        assertThatThrownBy(() -> service.getHeadcountEmployees(
                "CEO", null, null, null, null, PageRequest.of(0, 25)))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void getHeadcountEmployees_unknownSortField_throwsPropertyReferenceException() {
        assertThatThrownBy(() -> service.getHeadcountEmployees(
                null, null, null, null, null, PageRequest.of(0, 25, Sort.by("badField"))))
                .isInstanceOf(PropertyReferenceException.class);
    }

    @Test
    void getHeadcountEmployees_validFilters_delegatesToRepository() {
        Page<HeadcountEmployeeItemResponse> expected = new PageImpl<>(List.of(
                new HeadcountEmployeeItemResponse(
                        "u-1", "Asha Rao", "asha@example.test", "SE", "Software Engineer",
                        "SRM-COE", "Chennai", "SRM-COE", "SRM CoE", "Lead", 40, "ACTIVE")
        ));
        when(repository.findDesignationRankByCode("SE")).thenReturn(Optional.of((short) 20));
        when(repository.findHeadcountEmployees(
                eq(true), eq(Set.of()), eq("SE"), eq(null), eq(null), eq("ALL"), eq("asha"), any()))
                .thenReturn(expected);

        Page<HeadcountEmployeeItemResponse> result = service.getHeadcountEmployees(
                "se", null, null, "all", "asha", PageRequest.of(0, 25, Sort.by("fullName").ascending()));

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).fullName()).isEqualTo("Asha Rao");
    }

    @Test
    void getKpis_scalesCapacityToWorkingDaysAndUsesLastCutoffWorkingDayBefore1930Ist() {
        // Mon 2026-12-07 .. Thu 2026-12-10 = 4 working days; 15:30 IST is before 19:30 -> log cutoff date = Wed 2026-12-09
        LocalDate monday = LocalDate.of(2026, 12, 7);
        LocalDate today = LocalDate.of(2026, 12, 10);
        LocalDate yesterdayCutoff = LocalDate.of(2026, 12, 9);

        when(repository.findWorkloadSummaryForKpis(true, Set.of(), monday, today, 4, null, null))
                .thenReturn(new WorkloadKpiSummary(60L, 2400L, 1L, 2L)); // 60h * 4/6 = 40h (2400m) -> 100.0%
        when(repository.findTaskSummaryForKpis(true, Set.of(), today, null, null))
                .thenReturn(new TaskKpiSummary(12L, 3L));
        when(repository.countActiveProjects(true, Set.of(), null, null)).thenReturn(4L);
        when(repository.findDailyLogCompletion(true, Set.of(), yesterdayCutoff, null, null))
                .thenReturn(new ExecutiveKpiResponse.DailyLogCompletion(8L, 10L, 80.0, yesterdayCutoff));

        ExecutiveKpiResponse response = service.getKpis(null, null, null, null);

        assertThat(response.averageUtilisationPercent()).isEqualTo(100.0);
        assertThat(response.overCapacityEngineers()).isEqualTo(1L);
        assertThat(response.underCapacityEngineers()).isEqualTo(2L);
        assertThat(response.openTasks()).isEqualTo(12L);
        assertThat(response.overdueTasks()).isEqualTo(3L);
        assertThat(response.activeProjects()).isEqualTo(4L);
        assertThat(response.dailyLogCompletion().date()).isEqualTo(yesterdayCutoff);
        assertThat(response.unsupportedMetrics()).containsExactly("batches", "students", "batchesNeedingAttention");
    }

    @Test
    void getKpis_usesIstDateBetweenMidnightAnd0530Ist() {
        // 2026-12-10T20:00:00Z = 2026-12-11 01:30 IST (Friday) -> today is 2026-12-11, cutoff date is 2026-12-10
        Clock midnightClock = Clock.fixed(Instant.parse("2026-12-10T20:00:00Z"), ZoneOffset.UTC);
        ExecutiveReportServiceImpl istService = new ExecutiveReportServiceImpl(repository, scopeService, midnightClock);

        LocalDate monday = LocalDate.of(2026, 12, 7);
        LocalDate istToday = LocalDate.of(2026, 12, 11);
        LocalDate cutoffDay = LocalDate.of(2026, 12, 10);

        when(repository.findWorkloadSummaryForKpis(true, Set.of(), monday, istToday, 5, null, null))
                .thenReturn(new WorkloadKpiSummary(0L, 0L, 0L, 0L));
        when(repository.findTaskSummaryForKpis(true, Set.of(), istToday, null, null))
                .thenReturn(new TaskKpiSummary(0L, 0L));
        when(repository.countActiveProjects(true, Set.of(), null, null)).thenReturn(0L);
        when(repository.findDailyLogCompletion(true, Set.of(), cutoffDay, null, null))
                .thenReturn(new ExecutiveKpiResponse.DailyLogCompletion(0L, 0L, 0.0, cutoffDay));

        ExecutiveKpiResponse response = istService.getKpis(null, null, null, null);

        assertThat(response.asOfDate()).isEqualTo(istToday);
        assertThat(response.periodEnd()).isEqualTo(istToday);
        assertThat(response.dailyLogCompletion().date()).isEqualTo(cutoffDay);
    }

    @Test
    void getKpis_fromDateAfterToDate_throwsBusinessRule() {
        assertThatThrownBy(() -> service.getKpis(
                LocalDate.of(2026, 12, 11), LocalDate.of(2026, 12, 10), null, null))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("fromDate");
    }

    @Test
    void getKpis_rangeOver93Days_throwsBusinessRule() {
        assertThatThrownBy(() -> service.getKpis(
                LocalDate.of(1, 1, 1), LocalDate.of(2026, 12, 14), null, null))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("93 days");
    }

    @Test
    void getEngineerWorkload_invalidSort_throwsPropertyReferenceException() {
        assertThatThrownBy(() -> service.getEngineerWorkload(
                null, null, null, null, null, PageRequest.of(0, 25, Sort.by("unknownCol"))))
                .isInstanceOf(PropertyReferenceException.class);
    }

    @Test
    void getEngineerWorkload_validRequest_returnsPage() {
        LocalDate from = LocalDate.of(2026, 12, 7);
        LocalDate to = LocalDate.of(2026, 12, 10);
        Page<EngineerWorkloadResponse> expected = new PageImpl<>(List.of(
                new EngineerWorkloadResponse(
                        "u-1", "Ravi", "ravi@example.test", "SE", "Software Engineer",
                        "Bangalore", null, 40, 20, 32.0, 120.0, 4.0, 2L, 1L, 3L, true, false)
        ));
        when(repository.findEngineerWorkload(eq(true), eq(Set.of()), eq(from), eq(to), eq(4), eq(null), eq(null), eq(null), any()))
                .thenReturn(expected);

        Page<EngineerWorkloadResponse> page = service.getEngineerWorkload(
                from, to, null, null, null, PageRequest.of(0, 25, Sort.by("actualHours").descending()));

        assertThat(page.getContent()).hasSize(1);
        verify(repository).findEngineerWorkload(eq(true), eq(Set.of()), eq(from), eq(to), eq(4), eq(null), eq(null), eq(null), any());
    }
}

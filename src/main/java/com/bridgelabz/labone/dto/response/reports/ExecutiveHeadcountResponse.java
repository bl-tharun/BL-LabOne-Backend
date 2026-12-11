package com.bridgelabz.labone.dto.response.reports;

import java.util.List;

/**
 * Executive headcount overview matching the Headcount dashboard cards, location pills, and Designation x CoE matrix.
 */
public record ExecutiveHeadcountResponse(
        long employeesOverall,
        List<CoeLabCount> coeLabCounts,
        long outsideCoesCount,
        List<LocationCount> locationCounts,
        List<DesignationMatrixRow> designationMatrix,
        DesignationMatrixTotals columnTotals,
        AppliedFilters appliedFilters
) {

    public record CoeLabCount(
            String coeLabId,
            String coeCode,
            String coeName,
            String locationCode,
            String locationName,
            long count
    ) {
    }

    public record LocationCount(
            String locationId,
            String locationCode,
            String locationName,
            long count,
            boolean allLocations
    ) {
    }

    public record CoeCellCount(
            String coeCode,
            String coeName,
            long count
    ) {
    }

    public record DesignationMatrixRow(
            String designationCode,
            String designationName,
            short rank,
            List<CoeCellCount> coeCells,
            long outsideCoesCount,
            long total
    ) {
    }

    public record DesignationMatrixTotals(
            List<CoeCellCount> coeCells,
            long outsideCoesCount,
            long overallTotal
    ) {
    }

    public record AppliedFilters(
            String locationCode,
            String coeCode,
            Boolean outsideCoe
    ) {
    }
}

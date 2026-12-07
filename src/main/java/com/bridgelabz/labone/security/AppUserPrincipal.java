package com.bridgelabz.labone.security;

import com.bridgelabz.labone.dto.response.MeResponse;
import com.bridgelabz.labone.entity.AppUser;
import com.bridgelabz.labone.entity.Designation;
import java.util.Locale;

/**
 * Authenticated internal user context attached to each request after active-user verification (AUTH-03, AUTH-05).
 */
public record AppUserPrincipal(
        String id,
        String fullName,
        String email,
        String designationCode,
        String designationName,
        short rank,
        boolean logsTime,
        String homePage,
        String scopeLevel,
        String locationId,
        String coeLabId
) {

    public static AppUserPrincipal from(AppUser user, Designation designation) {
        return new AppUserPrincipal(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                designation.getCode(),
                designation.getName(),
                designation.getRank(),
                Boolean.TRUE.equals(designation.getLogsTime()),
                designation.getHomeView(),
                resolveScopeLevel(designation.getCode()),
                user.getLocationId(),
                user.getCoeLabId()
        );
    }

    public MeResponse toMeResponse() {
        return new MeResponse(
                id,
                fullName,
                email,
                new MeResponse.DesignationSummary(designationCode, designationName, rank, logsTime),
                new MeResponse.ScopeSummary(scopeLevel, locationId, coeLabId),
                homePage
        );
    }

    private static String resolveScopeLevel(String designationCode) {
        if (designationCode == null) {
            return "OWN";
        }
        return switch (designationCode.toUpperCase(Locale.ROOT)) {
            case "CEO", "COO", "CTO" -> "ORG";
            case "COE_HEAD", "ASST_PRACTICE_HEAD" -> "COE_LAB";
            case "ENG_LEAD" -> "REPORTING_LINE";
            case "MODULE_LEAD" -> "TEAM";
            default -> "OWN";
        };
    }
}

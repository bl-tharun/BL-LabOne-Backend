package com.bridgelabz.labone.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.bridgelabz.labone.IntegrationTest;
import com.bridgelabz.labone.dto.request.AppUserRequest;
import com.bridgelabz.labone.dto.request.CoeLabRequest;
import com.bridgelabz.labone.dto.request.LocationRequest;
import com.bridgelabz.labone.dto.request.UserSkillRequest;
import com.bridgelabz.labone.dto.response.AppUserResponse;
import com.bridgelabz.labone.dto.response.CoeLabResponse;
import com.bridgelabz.labone.dto.response.LocationResponse;
import com.bridgelabz.labone.dto.response.MeResponse;
import com.bridgelabz.labone.entity.AppUser;
import com.bridgelabz.labone.entity.AuditLog;
import com.bridgelabz.labone.repository.AppUserRepository;
import com.bridgelabz.labone.repository.AuditLogRepository;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * Every write records exactly one audit row (actor, before, after) in the same transaction as the change,
 * and the AuditLog mapping (JSON columns, occurred_at) works on TiDB.
 */
class AuditIntegrationTest extends IntegrationTest {

    private static final String BLR_LOCATION_ID = "e11d9569-f075-11f1-95c0-d6fb7ec8ddca";

    @Autowired private AppUserService appUserService;
    @Autowired private CoeLabService coeLabService;
    @Autowired private LocationService locationService;
    @Autowired private AppUserRepository appUserRepository;
    @Autowired private AuditLogRepository auditLogRepository;
    @Autowired private JdbcTemplate jdbc;

    private String suffix;
    private String actorId;

    @BeforeEach
    void signInActor() {
        suffix = UUID.randomUUID().toString().substring(0, 8);
        AppUser ceo = new AppUser();
        ceo.setEmail("audit.actor." + suffix + "@bridgelabz.com");
        ceo.setFullName("Audit Actor");
        ceo.setDesignationCode("CEO");
        ceo.setLocationId(BLR_LOCATION_ID);
        ceo.setStatus("ACTIVE");
        actorId = appUserRepository.save(ceo).getId();
        MeResponse actor = new MeResponse(actorId, ceo.getFullName(), ceo.getEmail(),
                new MeResponse.DesignationSummary("CEO", "CEO", (short) 100, false),
                new MeResponse.ScopeSummary("ORG", "Organization-wide", BLR_LOCATION_ID, null),
                "dashboard");
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(actor, null, List.of()));
    }

    @AfterEach
    void signOut() {
        SecurityContextHolder.clearContext();
        appUserRepository.deleteById(actorId);
    }

    @Test
    void userWritesRecordOneAuditRowEach() {
        AppUserResponse created = appUserService.createAppUser(userRequest("audit.user." + suffix + "@bridgelabz.com"));
        String id = created.getId();

        AppUserRequest update = userRequest("audit.user." + suffix + "@bridgelabz.com");
        update.setFullName("Audit Subject Renamed");
        appUserService.updateAppUser(id, update);
        appUserService.updateStatus(id, "INACTIVE");
        appUserService.updateSkills(id, List.of(skill("Java", (short) 3)));
        appUserService.deleteAppUser(id);

        assertCreate(single(id, "CREATE"));
        AuditLog updated = single(id, "UPDATE");
        assertUpdate(updated);
        assertThat(updated.getBeforeData()).contains("Audit Subject");
        assertThat(updated.getAfterData()).contains("Audit Subject Renamed");
        AuditLog status = single(id, "UPDATE_STATUS");
        assertUpdate(status);
        assertThat(status.getBeforeData()).contains("\"ACTIVE\"");
        assertThat(status.getAfterData()).contains("\"INACTIVE\"");
        AuditLog skills = single(id, "UPDATE_SKILLS");
        assertUpdate(skills);
        assertThat(skills.getBeforeData()).doesNotContain("Java");
        assertThat(skills.getAfterData()).contains("Java");
        assertDelete(single(id, "DELETE"));
        assertThat(single(id, "CREATE").getSubjectUserId()).isEqualTo(id);
    }

    @Test
    void deletingUserWhoSignedInAlsoDeletesTheirRefreshTokens() {
        String id = appUserService.createAppUser(userRequest("audit.signed.in." + suffix + "@bridgelabz.com")).getId();
        jdbc.update("INSERT INTO refresh_token (id, user_id, token_hash, expires_at) VALUES (?, ?, ?, ?)",
                UUID.randomUUID().toString(), id, "a".repeat(32) + suffix + "b".repeat(24),
                java.sql.Timestamp.from(java.time.Instant.now().plusSeconds(3600)));

        appUserService.deleteAppUser(id);

        assertThat(appUserRepository.existsById(id)).isFalse();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM refresh_token WHERE user_id = ?", Integer.class, id))
                .isZero();
    }

    @Test
    void coeLabWritesRecordOneAuditRowEach() {
        CoeLabResponse created = coeLabService.createCoeLab(coeLabRequest("Audit Lab " + suffix));
        String id = created.getId();
        coeLabService.updateCoeLab(id, coeLabRequest("Audit Lab Renamed " + suffix));
        coeLabService.deleteCoeLab(id);

        assertCreate(single(id, "CREATE"));
        assertUpdate(single(id, "UPDATE"));
        assertDelete(single(id, "DELETE"));
    }

    @Test
    void locationWritesRecordOneAuditRowEach() {
        LocationResponse created = locationService.createLocation(locationRequest("Audit City " + suffix));
        String id = created.getId();
        locationService.updateLocation(id, locationRequest("Audit City Renamed " + suffix));
        locationService.deleteLocation(id);

        assertCreate(single(id, "CREATE"));
        assertUpdate(single(id, "UPDATE"));
        assertDelete(single(id, "DELETE"));
    }

    @Test
    void failedChangeLeavesNoAuditRow() {
        String email = "audit.rollback." + suffix + "@bridgelabz.com";
        String id = appUserService.createAppUser(userRequest(email)).getId();
        try {
            AppUserRequest update = userRequest(email);
            update.setFullName("Should Not Persist");
            update.setLocationId(UUID.randomUUID().toString()); // no such location: the FK fails at flush/commit

            assertThatThrownBy(() -> appUserService.updateAppUser(id, update)).isInstanceOf(RuntimeException.class);

            assertThat(auditRows(id, "UPDATE")).isEmpty();
            assertThat(appUserRepository.findById(id).orElseThrow().getFullName()).isEqualTo("Audit Subject");
        } finally {
            appUserRepository.deleteById(id);
        }
    }

    private AuditLog single(String entityId, String action) {
        List<AuditLog> rows = auditRows(entityId, action);
        assertThat(rows).as("%s audit rows for %s", action, entityId).hasSize(1);
        AuditLog row = rows.get(0);
        assertThat(row.getActorId()).isEqualTo(actorId);
        assertThat(row.getOccurredAt()).isNotNull();
        return row;
    }

    private List<AuditLog> auditRows(String entityId, String action) {
        List<Long> ids = jdbc.queryForList(
                "SELECT id FROM audit_log WHERE entity_id = ? AND action = ?", Long.class, entityId, action);
        return auditLogRepository.findAllById(ids);
    }

    private static void assertCreate(AuditLog row) {
        assertThat(row.getBeforeData()).isNull();
        assertThat(row.getAfterData()).isNotBlank();
    }

    private static void assertUpdate(AuditLog row) {
        assertThat(row.getBeforeData()).isNotBlank();
        assertThat(row.getAfterData()).isNotBlank();
    }

    private static void assertDelete(AuditLog row) {
        assertThat(row.getBeforeData()).isNotBlank();
        assertThat(row.getAfterData()).isNull();
    }

    private static AppUserRequest userRequest(String email) {
        AppUserRequest request = new AppUserRequest();
        request.setEmail(email);
        request.setFullName("Audit Subject");
        request.setDesignationCode("SE");
        return request;
    }

    private static UserSkillRequest skill(String name, short level) {
        UserSkillRequest request = new UserSkillRequest();
        request.setSkillName(name);
        request.setLevel(level);
        return request;
    }

    private CoeLabRequest coeLabRequest(String name) {
        CoeLabRequest request = new CoeLabRequest();
        request.setCode("AUD-" + suffix);
        request.setName(name);
        request.setUniversity("Audit University");
        request.setLocationId(BLR_LOCATION_ID);
        return request;
    }

    private LocationRequest locationRequest(String name) {
        LocationRequest request = new LocationRequest();
        request.setCode("AUD-" + suffix);
        request.setName(name);
        request.setKind("BranchOffice");
        return request;
    }
}

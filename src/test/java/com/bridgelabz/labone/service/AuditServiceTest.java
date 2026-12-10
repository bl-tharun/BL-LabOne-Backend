package com.bridgelabz.labone.service;

import com.bridgelabz.labone.config.RequestContext;
import com.bridgelabz.labone.dto.response.MeResponse;
import com.bridgelabz.labone.entity.AuditLog;
import com.bridgelabz.labone.repository.AuditLogRepository;
import com.bridgelabz.labone.service.impl.AuditServiceImpl;
import tools.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuditServiceTest {

    @Mock AuditLogRepository auditLogRepository;
    @Mock RequestContext requestContext;

    AuditServiceImpl auditService;

    @BeforeEach
    void setUp() {
        auditService = new AuditServiceImpl(auditLogRepository, requestContext, new ObjectMapper());
    }

    @AfterEach
    void tearDown() {
        RequestContextHolder.resetRequestAttributes();
        SecurityContextHolder.clearContext();
    }

    @Test
    void log_create_savesRowWithExpectedFields() {
        inHttpRequest();
        Map<String, String> after = Map.of("id", "u1", "email", "a@b.com");

        auditService.log("CREATE", "app_user", "u1", "u1", "User created: a@b.com", null, after);

        AuditLog saved = savedEntry();
        assertThat(saved.getAction()).isEqualTo("CREATE");
        assertThat(saved.getEntityType()).isEqualTo("app_user");
        assertThat(saved.getEntityId()).isEqualTo("u1");
        assertThat(saved.getSubjectUserId()).isEqualTo("u1");
        assertThat(saved.getSummary()).isEqualTo("User created: a@b.com");
        assertThat(saved.getBeforeData()).isNull();
        assertThat(saved.getAfterData()).contains("a@b.com");
        assertThat(saved.getRequestId()).isEqualTo("req-abc");
        assertThat(saved.getIpAddress()).isEqualTo("127.0.0.1");
    }

    @Test
    void log_delete_savesRowWithBeforeDataAndNullAfter() {
        Map<String, String> before = Map.of("id", "u2", "email", "del@b.com");

        auditService.log("DELETE", "app_user", "u2", "u2", "User deleted: del@b.com", before, null);

        AuditLog saved = savedEntry();
        assertThat(saved.getAction()).isEqualTo("DELETE");
        assertThat(saved.getBeforeData()).contains("del@b.com");
        assertThat(saved.getAfterData()).isNull();
    }

    @Test
    void log_authenticatedCaller_recordsActor() {
        MeResponse caller = new MeResponse("actor-1", "Admin", "admin@b.com", null, null, "dashboard");
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(caller, null, List.of()));

        auditService.log("CREATE", "location", "loc1", null, "Location created: BLR", null, null);

        AuditLog saved = savedEntry();
        assertThat(saved.getActorId()).isEqualTo("actor-1");
        assertThat(saved.getSubjectUserId()).isNull();
    }

    @Test
    void log_noAuthentication_leavesActorNull() {
        auditService.log("CREATE", "location", "loc1", null, "Location created: BLR", null, null);

        assertThat(savedEntry().getActorId()).isNull();
    }

    @Test
    void logAsActor_usesGivenActor() {
        auditService.logAsActor("u3", "GOOGLE_SUBJECT_BOUND", "app_user", "u3", "u3", "bound", null, null);

        assertThat(savedEntry().getActorId()).isEqualTo("u3");
    }

    @Test
    void log_outsideHttpRequest_leavesRequestIdAndIpNull() {
        auditService.log("CREATE", "location", "loc1", null, "Location created: BLR", null, null);

        AuditLog saved = savedEntry();
        assertThat(saved.getRequestId()).isNull();
        assertThat(saved.getIpAddress()).isNull();
        verifyNoInteractions(requestContext);
    }

    private void inHttpRequest() {
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(new MockHttpServletRequest()));
        when(requestContext.getRequestId()).thenReturn("req-abc");
        when(requestContext.getIpAddress()).thenReturn("127.0.0.1");
    }

    private AuditLog savedEntry() {
        ArgumentCaptor<AuditLog> captor = ArgumentCaptor.forClass(AuditLog.class);
        verify(auditLogRepository).save(captor.capture());
        return captor.getValue();
    }
}

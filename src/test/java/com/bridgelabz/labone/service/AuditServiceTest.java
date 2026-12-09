package com.bridgelabz.labone.service;

import com.bridgelabz.labone.config.RequestContext;
import com.bridgelabz.labone.entity.AuditLog;
import com.bridgelabz.labone.repository.AuditLogRepository;
import com.bridgelabz.labone.service.impl.AuditServiceImpl;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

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
        when(requestContext.getRequestId()).thenReturn("req-abc");
        when(requestContext.getIpAddress()).thenReturn("127.0.0.1");
    }

    @Test
    void log_create_savesRowWithExpectedFields() {
        Map<String, String> after = Map.of("id", "u1", "email", "a@b.com");

        auditService.log("CREATE", "app_user", "u1", "u1", "User created: a@b.com", null, after);

        ArgumentCaptor<AuditLog> captor = ArgumentCaptor.forClass(AuditLog.class);
        verify(auditLogRepository).save(captor.capture());

        AuditLog saved = captor.getValue();
        assertThat(saved.getAction()).isEqualTo("CREATE");
        assertThat(saved.getEntityType()).isEqualTo("app_user");
        assertThat(saved.getEntityId()).isEqualTo("u1");
        assertThat(saved.getSubjectUserId()).isEqualTo("u1");
        assertThat(saved.getSummary()).isEqualTo("User created: a@b.com");
        assertThat(saved.getBeforeData()).isNull();
        assertThat(saved.getAfterData()).contains("a@b.com");
        assertThat(saved.getRequestId()).isEqualTo("req-abc");
        assertThat(saved.getActorId()).isNull();
        assertThat(saved.getIpAddress()).isEqualTo("127.0.0.1");
    }

    @Test
    void log_delete_savesRowWithBeforeDataAndNullAfter() {
        Map<String, String> before = Map.of("id", "u2", "email", "del@b.com");

        auditService.log("DELETE", "app_user", "u2", "u2", "User deleted: del@b.com", before, null);

        ArgumentCaptor<AuditLog> captor = ArgumentCaptor.forClass(AuditLog.class);
        verify(auditLogRepository).save(captor.capture());

        AuditLog saved = captor.getValue();
        assertThat(saved.getAction()).isEqualTo("DELETE");
        assertThat(saved.getBeforeData()).contains("del@b.com");
        assertThat(saved.getAfterData()).isNull();
    }

    @Test
    void log_nonUserEntity_nullSubjectUserId() {
        auditService.log("CREATE", "location", "loc1", null, "Location created: BLR", null, null);

        ArgumentCaptor<AuditLog> captor = ArgumentCaptor.forClass(AuditLog.class);
        verify(auditLogRepository).save(captor.capture());

        assertThat(captor.getValue().getSubjectUserId()).isNull();
        assertThat(captor.getValue().getActorId()).isNull();
    }
}

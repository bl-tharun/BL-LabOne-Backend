package com.bridgelabz.labone.service.impl;

import com.bridgelabz.labone.config.RequestContext;
import com.bridgelabz.labone.dto.response.MeResponse;
import com.bridgelabz.labone.entity.AuditLog;
import com.bridgelabz.labone.repository.AuditLogRepository;
import com.bridgelabz.labone.service.AuditService;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestContextHolder;

@Service
public class AuditServiceImpl implements AuditService {

    private static final Logger log = LoggerFactory.getLogger(AuditServiceImpl.class);

    private final AuditLogRepository auditLogRepository;
    private final RequestContext requestContext;
    private final ObjectMapper objectMapper;

    public AuditServiceImpl(AuditLogRepository auditLogRepository,
                            RequestContext requestContext,
                            ObjectMapper objectMapper) {
        this.auditLogRepository = auditLogRepository;
        this.requestContext = requestContext;
        this.objectMapper = objectMapper;
    }

    @Override
    public void log(String action, String entityType, String entityId,
                    String subjectUserId, String summary, Object before, Object after) {
        logAsActor(currentActorId(), action, entityType, entityId, subjectUserId, summary, before, after);
    }

    @Override
    public void logAsActor(String actorId, String action, String entityType, String entityId,
                           String subjectUserId, String summary, Object before, Object after) {
        AuditLog entry = new AuditLog();
        entry.setActorId(actorId);
        entry.setAction(action);
        entry.setEntityType(entityType);
        entry.setEntityId(entityId);
        entry.setSubjectUserId(subjectUserId);
        entry.setSummary(summary);
        entry.setBeforeData(toJson(before, entityType, entityId));
        entry.setAfterData(toJson(after, entityType, entityId));
        // The request-scoped RequestContext only exists inside an HTTP request (not in e.g. batch jobs).
        if (RequestContextHolder.getRequestAttributes() != null) {
            entry.setRequestId(requestContext.getRequestId());
            entry.setIpAddress(requestContext.getIpAddress());
        }
        auditLogRepository.save(entry);
    }

    private static String currentActorId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication != null && authentication.getPrincipal() instanceof MeResponse me ? me.id() : null;
    }

    private String toJson(Object obj, String entityType, String entityId) {
        if (obj == null) return null;
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (JacksonException e) {
            log.warn("Audit data for {} {} could not be serialized; storing a placeholder", entityType, entityId, e);
            return "{\"error\":\"serialization_failed\"}";
        }
    }
}

package com.bridgelabz.labone.service.impl;

import com.bridgelabz.labone.config.RequestContext;
import com.bridgelabz.labone.entity.AuditLog;
import com.bridgelabz.labone.repository.AuditLogRepository;
import com.bridgelabz.labone.service.AuditService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;

@Service
public class AuditServiceImpl implements AuditService {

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
        AuditLog entry = new AuditLog();
        // actorId is null until authentication is added (FK constraint disallows arbitrary strings)
        entry.setAction(action);
        entry.setEntityType(entityType);
        entry.setEntityId(entityId);
        entry.setSubjectUserId(subjectUserId);
        entry.setSummary(summary);
        entry.setBeforeData(toJson(before));
        entry.setAfterData(toJson(after));
        entry.setRequestId(requestContext.getRequestId());
        entry.setIpAddress(requestContext.getIpAddress());
        auditLogRepository.save(entry);
    }

    private String toJson(Object obj) {
        if (obj == null) return null;
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (JsonProcessingException e) {
            return "{\"error\":\"serialization_failed\"}";
        }
    }
}

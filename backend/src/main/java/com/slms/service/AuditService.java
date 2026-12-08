package com.slms.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.slms.domain.entity.AuditLog;
import com.slms.repository.AuditLogRepository;
import com.slms.security.CurrentUserService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

/**
 * Writes an immutable audit row for every state-changing operation. The "before"
 * and "after" payloads are small maps, deliberately not entities, so the trail
 * stays readable and cannot trigger lazy loading.
 */
@Service
public class AuditService {

    private static final Logger log = LoggerFactory.getLogger(AuditService.class);

    private final AuditLogRepository repository;
    private final CurrentUserService currentUserService;
    private final ObjectMapper objectMapper;

    public AuditService(AuditLogRepository repository, CurrentUserService currentUserService,
                        ObjectMapper objectMapper) {
        this.repository = repository;
        this.currentUserService = currentUserService;
        this.objectMapper = objectMapper;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void record(String action, String entity, Object entityId, Map<String, Object> before,
                       Map<String, Object> after) {
        AuditLog entry = new AuditLog();
        entry.setActorId(currentUserService.idOrNull());
        entry.setAction(action);
        entry.setEntity(entity);
        entry.setEntityId(entityId == null ? null : String.valueOf(entityId));
        entry.setBeforeJson(json(before));
        entry.setAfterJson(json(after));
        repository.save(entry);
    }

    private String json(Map<String, Object> value) {
        if (value == null || value.isEmpty()) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException ex) {
            log.warn("Could not serialise audit payload", ex);
            return null;
        }
    }
}

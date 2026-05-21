package com.att.tdp.issueflow.service;

import com.att.tdp.issueflow.domain.AuditAction;
import com.att.tdp.issueflow.domain.AuditActor;
import com.att.tdp.issueflow.domain.AuditEntityType;
import com.att.tdp.issueflow.domain.AuditLog;
import com.att.tdp.issueflow.repository.AuditLogRepository;
import com.att.tdp.issueflow.security.AuthenticatedUser;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.util.Map;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class AuditLogService {

	private final AuditLogRepository auditLogRepository;
	private final ObjectMapper objectMapper;

	public AuditLogService(AuditLogRepository auditLogRepository, ObjectMapper objectMapper) {
		this.auditLogRepository = auditLogRepository;
		this.objectMapper = objectMapper;
	}

	public void recordUserAction(AuditAction action, AuditEntityType entityType, Long entityId, Map<String, Object> changes) {
		record(action, entityType, entityId, currentUserId(), AuditActor.USER, changes);
	}

	public void recordSystemAction(AuditAction action, AuditEntityType entityType, Long entityId, Map<String, Object> changes) {
		record(action, entityType, entityId, null, AuditActor.SYSTEM, changes);
	}

	private void record(
			AuditAction action,
			AuditEntityType entityType,
			Long entityId,
			Long performedBy,
			AuditActor actor,
			Map<String, Object> changes) {
		AuditLog entry = new AuditLog();
		entry.setAction(action);
		entry.setEntityType(entityType);
		entry.setEntityId(entityId);
		entry.setPerformedBy(performedBy);
		entry.setActor(actor);
		entry.setTimestamp(Instant.now());
		if (changes != null && !changes.isEmpty()) {
			entry.setChanges(toJson(changes));
		}
		auditLogRepository.save(entry);
	}

	private Long currentUserId() {
		var authentication = SecurityContextHolder.getContext().getAuthentication();
		if (authentication != null && authentication.getPrincipal() instanceof AuthenticatedUser user) {
			return user.getUser().getId();
		}
		return null;
	}

	private String toJson(Map<String, Object> changes) {
		try {
			return objectMapper.writeValueAsString(changes);
		}
		catch (JsonProcessingException ex) {
			return changes.toString();
		}
	}
}

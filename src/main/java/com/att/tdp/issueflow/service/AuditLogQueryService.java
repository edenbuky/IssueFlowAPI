package com.att.tdp.issueflow.service;

import com.att.tdp.issueflow.domain.AuditAction;
import com.att.tdp.issueflow.domain.AuditActor;
import com.att.tdp.issueflow.domain.AuditEntityType;
import com.att.tdp.issueflow.dto.AuditLogResponse;
import com.att.tdp.issueflow.repository.AuditLogRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class AuditLogQueryService {

	private final AuditLogRepository auditLogRepository;

	public AuditLogQueryService(AuditLogRepository auditLogRepository) {
		this.auditLogRepository = auditLogRepository;
	}

	public List<AuditLogResponse> findFiltered(
			AuditEntityType entityType,
			Long entityId,
			AuditAction action,
			AuditActor actor) {
		return auditLogRepository.findFiltered(entityType, entityId, action, actor).stream()
				.map(AuditLogResponse::from)
				.toList();
	}
}

package com.att.tdp.issueflow.dto;

import com.att.tdp.issueflow.domain.AuditAction;
import com.att.tdp.issueflow.domain.AuditActor;
import com.att.tdp.issueflow.domain.AuditEntityType;
import com.att.tdp.issueflow.domain.AuditLog;
import java.time.Instant;

public record AuditLogResponse(
		Long id,
		AuditAction action,
		AuditEntityType entityType,
		Long entityId,
		Long performedBy,
		AuditActor actor,
		Instant timestamp) {

	public static AuditLogResponse from(AuditLog log) {
		return new AuditLogResponse(
				log.getId(),
				log.getAction(),
				log.getEntityType(),
				log.getEntityId(),
				log.getPerformedBy(),
				log.getActor(),
				log.getTimestamp());
	}
}

package com.att.tdp.issueflow.controller;

import com.att.tdp.issueflow.domain.AuditAction;
import com.att.tdp.issueflow.domain.AuditActor;
import com.att.tdp.issueflow.domain.AuditEntityType;
import com.att.tdp.issueflow.dto.AuditLogResponse;
import com.att.tdp.issueflow.service.AuditLogQueryService;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/audit-logs")
@PreAuthorize("hasRole('ADMIN')")
public class AuditLogController {

	private final AuditLogQueryService auditLogQueryService;

	public AuditLogController(AuditLogQueryService auditLogQueryService) {
		this.auditLogQueryService = auditLogQueryService;
	}

	@GetMapping
	public List<AuditLogResponse> getAuditLogs(
			@RequestParam(required = false) AuditEntityType entityType,
			@RequestParam(required = false) Long entityId,
			@RequestParam(required = false) AuditAction action,
			@RequestParam(required = false) AuditActor actor) {
		return auditLogQueryService.findFiltered(entityType, entityId, action, actor);
	}
}

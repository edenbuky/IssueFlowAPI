package com.att.tdp.issueflow.repository;

import com.att.tdp.issueflow.domain.AuditAction;
import com.att.tdp.issueflow.domain.AuditActor;
import com.att.tdp.issueflow.domain.AuditEntityType;
import com.att.tdp.issueflow.domain.AuditLog;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {

	@Query("""
			SELECT a FROM AuditLog a
			WHERE (:entityType IS NULL OR a.entityType = :entityType)
			  AND (:entityId IS NULL OR a.entityId = :entityId)
			  AND (:action IS NULL OR a.action = :action)
			  AND (:actor IS NULL OR a.actor = :actor)
			ORDER BY a.timestamp DESC
			""")
	List<AuditLog> findFiltered(
			@Param("entityType") AuditEntityType entityType,
			@Param("entityId") Long entityId,
			@Param("action") AuditAction action,
			@Param("actor") AuditActor actor);
}

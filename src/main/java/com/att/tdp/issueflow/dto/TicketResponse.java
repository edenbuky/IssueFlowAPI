package com.att.tdp.issueflow.dto;

import com.att.tdp.issueflow.domain.Ticket;
import com.att.tdp.issueflow.domain.TicketPriority;
import com.att.tdp.issueflow.domain.TicketStatus;
import com.att.tdp.issueflow.domain.TicketType;
import java.time.Instant;

public record TicketResponse(
		Long id,
		String title,
		String description,
		TicketStatus status,
		TicketPriority priority,
		TicketType type,
		Long projectId,
		Long assigneeId,
		Long createdById,
		Instant dueDate,
		boolean isOverdue,
		Long version) {

	public static TicketResponse from(Ticket ticket) {
		return new TicketResponse(
				ticket.getId(),
				ticket.getTitle(),
				ticket.getDescription(),
				ticket.getStatus(),
				ticket.getPriority(),
				ticket.getType(),
				ticket.getProjectId(),
				ticket.getAssigneeId(),
				ticket.getCreatedById(),
				ticket.getDueDate(),
				ticket.isOverdue(),
				ticket.getVersion());
	}
}

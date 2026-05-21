package com.att.tdp.issueflow.dto;

import com.att.tdp.issueflow.domain.TicketPriority;
import com.att.tdp.issueflow.domain.TicketStatus;
import java.time.Instant;

public record UpdateTicketRequest(
		String title,
		String description,
		TicketStatus status,
		TicketPriority priority,
		Long assigneeId,
		Instant dueDate,
		Long version) {

	public boolean hasUpdates() {
		return title != null || description != null || status != null || priority != null || assigneeId != null
				|| dueDate != null;
	}

	public void validate() {
		if (!hasUpdates()) {
			throw new IllegalArgumentException("At least one field must be provided");
		}
		if (version == null) {
			throw new IllegalArgumentException("version is required");
		}
	}
}

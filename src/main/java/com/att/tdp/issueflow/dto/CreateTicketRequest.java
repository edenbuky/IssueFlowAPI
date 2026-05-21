package com.att.tdp.issueflow.dto;

import com.att.tdp.issueflow.domain.TicketPriority;
import com.att.tdp.issueflow.domain.TicketStatus;
import com.att.tdp.issueflow.domain.TicketType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;

public record CreateTicketRequest(
		@NotBlank @Size(max = 255) String title,
		String description,
		TicketStatus status,
		@NotNull TicketPriority priority,
		@NotNull TicketType type,
		@NotNull Long projectId,
		Long assigneeId,
		Instant dueDate) {
}

package com.att.tdp.issueflow.dto;

import com.att.tdp.issueflow.domain.Ticket;
import com.att.tdp.issueflow.domain.TicketStatus;

public record BlockerTicketResponse(Long id, String title, TicketStatus status) {

	public static BlockerTicketResponse from(Ticket ticket) {
		return new BlockerTicketResponse(ticket.getId(), ticket.getTitle(), ticket.getStatus());
	}
}

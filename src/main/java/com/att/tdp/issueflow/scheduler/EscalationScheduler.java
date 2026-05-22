package com.att.tdp.issueflow.scheduler;

import com.att.tdp.issueflow.domain.AuditAction;
import com.att.tdp.issueflow.domain.AuditEntityType;
import com.att.tdp.issueflow.domain.Ticket;
import com.att.tdp.issueflow.domain.TicketPriority;
import com.att.tdp.issueflow.repository.TicketRepository;
import com.att.tdp.issueflow.service.AuditLogService;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class EscalationScheduler {

	private final TicketRepository ticketRepository;
	private final AuditLogService auditLogService;

	public EscalationScheduler(TicketRepository ticketRepository, AuditLogService auditLogService) {
		this.ticketRepository = ticketRepository;
		this.auditLogService = auditLogService;
	}

	@Scheduled(fixedDelayString = "${app.escalation.interval-ms}")
	@Transactional
	public void escalateOverdueTickets() {
		Instant now = Instant.now();
		List<Ticket> overdueTickets = ticketRepository.findOverdueTickets(now);

		for (Ticket ticket : overdueTickets) {
			if (ticket.getPriority() == TicketPriority.CRITICAL) {
				if (!ticket.isOverdue()) {
					ticket.setOverdue(true);
					ticketRepository.save(ticket);
					recordEscalation(ticket, Map.of("isOverdue", true));
				}
			}
			else {
				TicketPriority previous = ticket.getPriority();
				TicketPriority next = nextPriority(previous);
				ticket.setPriority(next);
				ticketRepository.save(ticket);
				recordEscalation(ticket, Map.of(
						"previousPriority", previous.name(),
						"newPriority", next.name()));
			}
		}
	}

	private TicketPriority nextPriority(TicketPriority current) {
		return switch (current) {
			case LOW -> TicketPriority.MEDIUM;
			case MEDIUM -> TicketPriority.HIGH;
			case HIGH -> TicketPriority.CRITICAL;
			case CRITICAL -> TicketPriority.CRITICAL;
		};
	}

	private void recordEscalation(Ticket ticket, Map<String, Object> changes) {
		Map<String, Object> auditChanges = new HashMap<>(changes);
		auditChanges.put("ticketId", ticket.getId());
		auditLogService.recordSystemAction(
				AuditAction.AUTO_ESCALATE,
				AuditEntityType.TICKET,
				ticket.getId(),
				auditChanges);
	}
}

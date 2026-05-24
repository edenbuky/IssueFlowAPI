package com.att.tdp.issueflow.service;

import com.att.tdp.issueflow.domain.AuditAction;
import com.att.tdp.issueflow.domain.AuditEntityType;
import com.att.tdp.issueflow.domain.Ticket;
import com.att.tdp.issueflow.domain.TicketDependency;
import com.att.tdp.issueflow.dto.BlockerTicketResponse;
import com.att.tdp.issueflow.dto.CreateTicketDependencyRequest;
import com.att.tdp.issueflow.exception.ConflictException;
import com.att.tdp.issueflow.exception.ResourceNotFoundException;
import com.att.tdp.issueflow.repository.TicketDependencyRepository;
import com.att.tdp.issueflow.repository.TicketRepository;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class TicketDependencyService {

	private final TicketDependencyRepository ticketDependencyRepository;
	private final TicketRepository ticketRepository;
	private final TicketService ticketService;
	private final AuditLogService auditLogService;

	public TicketDependencyService(
			TicketDependencyRepository ticketDependencyRepository,
			TicketRepository ticketRepository,
			TicketService ticketService,
			AuditLogService auditLogService) {
		this.ticketDependencyRepository = ticketDependencyRepository;
		this.ticketRepository = ticketRepository;
		this.ticketService = ticketService;
		this.auditLogService = auditLogService;
	}

	public void addDependency(Long ticketId, CreateTicketDependencyRequest request) {
		Ticket blocked = ticketService.findActiveEntity(ticketId);
		Ticket blocker = ticketRepository.findById(request.blockedBy())
				.orElseThrow(() -> new ResourceNotFoundException("Ticket not found: " + request.blockedBy()));

		if (ticketId.equals(request.blockedBy())) {
			throw new IllegalArgumentException("A ticket cannot block itself");
		}

		if (!blocked.getProjectId().equals(blocker.getProjectId())) {
			throw new IllegalArgumentException("Tickets must belong to the same project");
		}

		if (wouldCreateCycle(ticketId, request.blockedBy())) {
			throw new IllegalArgumentException("Circular dependency detected");
		}

		if (ticketDependencyRepository.existsByTicketIdAndBlockerId(ticketId, request.blockedBy())) {
			throw new ConflictException(
					"Ticket " + ticketId + " is already blocked by ticket " + request.blockedBy());
		}

		TicketDependency dependency = new TicketDependency();
		dependency.setTicketId(ticketId);
		dependency.setBlockerId(request.blockedBy());
		TicketDependency saved = ticketDependencyRepository.save(dependency);

		auditLogService.recordUserAction(
				AuditAction.CREATE,
				AuditEntityType.TICKET_DEPENDENCY,
				saved.getId(),
				Map.of("ticketId", ticketId, "blockerId", request.blockedBy()));
	}

	@Transactional(readOnly = true)
	public List<BlockerTicketResponse> listBlockers(Long ticketId) {
		ticketService.findActiveEntity(ticketId);
		return ticketDependencyRepository.findByTicketId(ticketId).stream()
				.map(dep -> ticketRepository.findById(dep.getBlockerId())
						.orElseThrow(() -> new ResourceNotFoundException("Blocker ticket not found: " + dep.getBlockerId())))
				.map(BlockerTicketResponse::from)
				.toList();
	}

	public void removeDependency(Long ticketId, Long blockerId) {
		ticketService.findActiveEntity(ticketId);
		if (!ticketDependencyRepository.existsByTicketIdAndBlockerId(ticketId, blockerId)) {
			throw new ResourceNotFoundException(
					"Dependency not found for ticket " + ticketId + " and blocker " + blockerId);
		}

		ticketDependencyRepository.deleteByTicketIdAndBlockerId(ticketId, blockerId);
		auditLogService.recordUserAction(
				AuditAction.DELETE,
				AuditEntityType.TICKET_DEPENDENCY,
				blockerId,
				Map.of("ticketId", ticketId, "blockerId", blockerId));
	}

	private boolean wouldCreateCycle(Long ticketId, Long blockerId) {
		Set<Long> visited = new HashSet<>();
		Queue<Long> queue = new ArrayDeque<>();
		queue.add(blockerId);

		while (!queue.isEmpty()) {
			Long current = queue.poll();
			if (current.equals(ticketId)) {
				return true;
			}
			if (!visited.add(current)) {
				continue;
			}
			for (TicketDependency dependency : ticketDependencyRepository.findByTicketId(current)) {
				queue.add(dependency.getBlockerId());
			}
		}
		return false;
	}
}

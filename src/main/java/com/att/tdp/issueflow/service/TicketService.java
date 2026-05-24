package com.att.tdp.issueflow.service;

import com.att.tdp.issueflow.domain.AuditAction;
import com.att.tdp.issueflow.domain.AuditEntityType;
import com.att.tdp.issueflow.domain.Ticket;
import com.att.tdp.issueflow.domain.TicketStatus;
import com.att.tdp.issueflow.dto.CreateTicketRequest;
import com.att.tdp.issueflow.dto.TicketResponse;
import com.att.tdp.issueflow.dto.UpdateTicketRequest;
import com.att.tdp.issueflow.exception.ConflictException;
import com.att.tdp.issueflow.exception.ResourceNotFoundException;
import com.att.tdp.issueflow.repository.ProjectMemberRepository;
import com.att.tdp.issueflow.repository.TicketDependencyRepository;
import com.att.tdp.issueflow.repository.TicketRepository;
import com.att.tdp.issueflow.repository.UserRepository;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class TicketService {

	private final TicketRepository ticketRepository;
	private final TicketDependencyRepository ticketDependencyRepository;
	private final ProjectMemberRepository projectMemberRepository;
	private final UserRepository userRepository;
	private final ProjectService projectService;
	private final AuditLogService auditLogService;
	private final AutoAssignmentService autoAssignmentService;
	private final AuthorizationService authorizationService;

	public TicketService(
			TicketRepository ticketRepository,
			TicketDependencyRepository ticketDependencyRepository,
			ProjectMemberRepository projectMemberRepository,
			UserRepository userRepository,
			ProjectService projectService,
			AuditLogService auditLogService,
			AutoAssignmentService autoAssignmentService,
			AuthorizationService authorizationService) {
		this.ticketRepository = ticketRepository;
		this.ticketDependencyRepository = ticketDependencyRepository;
		this.projectMemberRepository = projectMemberRepository;
		this.userRepository = userRepository;
		this.projectService = projectService;
		this.auditLogService = auditLogService;
		this.autoAssignmentService = autoAssignmentService;
		this.authorizationService = authorizationService;
	}

	@Transactional(noRollbackFor = ConflictException.class)
	public TicketResponse create(CreateTicketRequest request) {
		return createInternal(request, authorizationService.currentUserId(), true);
	}

	@Transactional(noRollbackFor = ConflictException.class)
	public TicketResponse createForImport(CreateTicketRequest request, Long createdByUserId) {
		return createInternal(request, createdByUserId, false);
	}

	public Optional<String> validateAssigneeForImport(Long projectId, Long assigneeId) {
		if (!userRepository.existsById(assigneeId)) {
			return Optional.of("assignee user " + assigneeId + " does not exist");
		}
		if (!projectMemberRepository.existsByProjectIdAndUserId(projectId, assigneeId)) {
			return Optional.of("assignee user " + assigneeId + " is not a project member");
		}
		return Optional.empty();
	}

	public TicketResponse update(Long ticketId, UpdateTicketRequest request) {
		request.validate();
		Ticket ticket = findActiveTicket(ticketId);
		authorizationService.requireTicketUpdatePermission(ticket);

		if (ticket.getStatus() == TicketStatus.DONE) {
			throw new ConflictException("Done tickets cannot be updated");
		}

		if (!Objects.equals(ticket.getVersion(), request.version())) {
			throw new ConflictException("Resource was modified by another user");
		}

		if (request.status() != null) {
			validateStatusTransition(ticket.getStatus(), request.status());
			if (request.status() == TicketStatus.DONE) {
				validateNoUnresolvedBlockers(ticketId);
			}
		}

		String nextTitle = request.title() != null ? request.title() : ticket.getTitle();
		String nextDescription = request.description() != null ? request.description() : ticket.getDescription();
		ensureUniqueInProject(ticket.getProjectId(), nextTitle, nextDescription, ticketId);

		Map<String, Object> changes = new HashMap<>();

		if (request.title() != null) {
			changes.put("title", request.title());
			ticket.setTitle(request.title());
		}
		if (request.description() != null) {
			changes.put("description", request.description());
			ticket.setDescription(request.description());
		}
		if (request.priority() != null) {
			changes.put("priority", request.priority().name());
			ticket.setPriority(request.priority());
			ticket.setOverdue(false);
		}
		if (request.assigneeId() != null) {
			validateAssignee(ticket.getProjectId(), request.assigneeId());
			changes.put("assigneeId", request.assigneeId());
			ticket.setAssigneeId(request.assigneeId());
		}
		if (request.dueDate() != null) {
			changes.put("dueDate", request.dueDate().toString());
			ticket.setDueDate(request.dueDate());
		}
		if (request.status() != null) {
			changes.put("status", request.status().name());
			ticket.setStatus(request.status());
		}

		Ticket saved = ticketRepository.saveAndFlush(ticket);
		auditLogService.recordUserAction(AuditAction.UPDATE, AuditEntityType.TICKET, saved.getId(), changes);
		return TicketResponse.from(saved);
	}

	public void softDelete(Long ticketId) {
		Ticket ticket = findActiveTicket(ticketId);
		authorizationService.requireTicketDeletePermission(ticket);
		ticket.setDeletedAt(Instant.now());
		ticketRepository.save(ticket);
		auditLogService.recordUserAction(AuditAction.DELETE, AuditEntityType.TICKET, ticketId, Map.of());
	}

	public TicketResponse restore(Long ticketId) {
		Ticket ticket = ticketRepository.findById(ticketId)
				.filter(t -> t.getDeletedAt() != null)
				.orElseThrow(() -> new ResourceNotFoundException("Deleted ticket not found: " + ticketId));
		ensureUniqueInProject(ticket.getProjectId(), ticket.getTitle(), ticket.getDescription(), ticketId);
		ticket.setDeletedAt(null);
		Ticket saved = ticketRepository.save(ticket);
		auditLogService.recordUserAction(AuditAction.RESTORE, AuditEntityType.TICKET, ticketId, Map.of());
		return TicketResponse.from(saved);
	}

	@Transactional(readOnly = true)
	public List<TicketResponse> findByProject(Long projectId) {
		projectService.findActiveEntity(projectId);
		return ticketRepository.findByProjectIdAndDeletedAtIsNull(projectId).stream()
				.map(TicketResponse::from)
				.toList();
	}

	@Transactional(readOnly = true)
	public List<TicketResponse> findDeletedByProject(Long projectId) {
		return ticketRepository.findByProjectIdAndDeletedAtIsNotNull(projectId).stream()
				.map(TicketResponse::from)
				.toList();
	}

	@Transactional(readOnly = true)
	public TicketResponse findById(Long ticketId) {
		return TicketResponse.from(findActiveTicket(ticketId));
	}

	@Transactional(readOnly = true)
	public Ticket findActiveEntity(Long ticketId) {
		return findActiveTicket(ticketId);
	}

	private TicketResponse createInternal(CreateTicketRequest request, Long createdByUserId, boolean validateAssignee) {
		projectService.findActiveEntity(request.projectId());
		ensureUniqueInProject(request.projectId(), request.title(), request.description(), null);

		Ticket ticket = new Ticket();
		ticket.setTitle(request.title());
		ticket.setDescription(request.description());
		ticket.setStatus(request.status() != null ? request.status() : TicketStatus.TODO);
		ticket.setPriority(request.priority());
		ticket.setType(request.type());
		ticket.setProjectId(request.projectId());
		ticket.setDueDate(request.dueDate());
		ticket.setOverdue(false);
		ticket.setCreatedById(createdByUserId);

		if (request.assigneeId() != null) {
			if (validateAssignee) {
				validateAssignee(request.projectId(), request.assigneeId());
			}
			ticket.setAssigneeId(request.assigneeId());
		}
		else {
			autoAssignmentService.resolveAssignee(request.projectId()).ifPresent(ticket::setAssigneeId);
		}

		Ticket saved = ticketRepository.save(ticket);
		auditLogService.recordUserAction(AuditAction.CREATE, AuditEntityType.TICKET, saved.getId(), Map.of(
				"title", saved.getTitle(),
				"projectId", saved.getProjectId()));
		if (request.assigneeId() == null && saved.getAssigneeId() != null) {
			autoAssignmentService.recordAutoAssign(saved.getId(), saved.getAssigneeId());
		}
		return TicketResponse.from(saved);
	}

	private Ticket findActiveTicket(Long ticketId) {
		Ticket ticket = ticketRepository.findByIdAndDeletedAtIsNull(ticketId)
				.orElseThrow(() -> new ResourceNotFoundException("Ticket not found: " + ticketId));
		projectService.findActiveEntity(ticket.getProjectId());
		return ticket;
	}

	private void validateAssignee(Long projectId, Long assigneeId) {
		if (!userRepository.existsById(assigneeId)) {
			throw new IllegalArgumentException("Assignee user not found: " + assigneeId);
		}
		if (!projectMemberRepository.existsByProjectIdAndUserId(projectId, assigneeId)) {
			throw new IllegalArgumentException("Assignee is not a project member");
		}
	}

	private void validateStatusTransition(TicketStatus current, TicketStatus next) {
		if (next.ordinal() <= current.ordinal()) {
			throw new IllegalArgumentException("Status can only move forward in the lifecycle");
		}
		if (next.ordinal() != current.ordinal() + 1) {
			throw new IllegalArgumentException("Status must advance one step at a time");
		}
	}

	private void validateNoUnresolvedBlockers(Long ticketId) {
		boolean hasUnresolved = ticketDependencyRepository.findByTicketId(ticketId).stream()
				.map(dep -> ticketRepository.findById(dep.getBlockerId())
						.orElseThrow(() -> new ResourceNotFoundException("Blocker ticket not found: " + dep.getBlockerId())))
				.anyMatch(blocker -> blocker.getStatus() != TicketStatus.DONE);
		if (hasUnresolved) {
			throw new IllegalArgumentException("Ticket cannot transition to DONE while blockers are unresolved");
		}
	}

	private void ensureUniqueInProject(Long projectId, String title, String description, Long excludeTicketId) {
		boolean duplicate = excludeTicketId == null
				? ticketRepository.existsByProjectIdAndTitleAndDescriptionAndDeletedAtIsNull(
						projectId, title, description)
				: ticketRepository.existsByProjectIdAndTitleAndDescriptionAndDeletedAtIsNullAndIdNot(
						projectId, title, description, excludeTicketId);
		if (duplicate) {
			throw new ConflictException("A ticket with the same title and description already exists in this project");
		}
	}
}

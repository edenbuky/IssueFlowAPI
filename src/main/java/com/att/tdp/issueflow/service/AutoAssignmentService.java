package com.att.tdp.issueflow.service;

import com.att.tdp.issueflow.domain.AuditAction;
import com.att.tdp.issueflow.domain.AuditEntityType;
import com.att.tdp.issueflow.domain.ProjectMember;
import com.att.tdp.issueflow.domain.TicketStatus;
import com.att.tdp.issueflow.domain.User;
import com.att.tdp.issueflow.domain.UserRole;
import com.att.tdp.issueflow.dto.WorkloadEntryResponse;
import com.att.tdp.issueflow.repository.ProjectMemberRepository;
import com.att.tdp.issueflow.repository.TicketRepository;
import com.att.tdp.issueflow.repository.UserRepository;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class AutoAssignmentService {

	private final ProjectMemberRepository projectMemberRepository;
	private final UserRepository userRepository;
	private final TicketRepository ticketRepository;
	private final AuditLogService auditLogService;

	public AutoAssignmentService(
			ProjectMemberRepository projectMemberRepository,
			UserRepository userRepository,
			TicketRepository ticketRepository,
			AuditLogService auditLogService) {
		this.projectMemberRepository = projectMemberRepository;
		this.userRepository = userRepository;
		this.ticketRepository = ticketRepository;
		this.auditLogService = auditLogService;
	}

	public Optional<Long> resolveAssignee(Long projectId) {
		return projectMemberRepository.findByProjectId(projectId).stream()
				.map(ProjectMember::getUserId)
				.map(userRepository::findById)
				.flatMap(Optional::stream)
				.filter(user -> user.getRole() == UserRole.DEVELOPER)
				.min(Comparator
						.comparingLong((User user) -> countOpenTickets(projectId, user.getId()))
						.thenComparingLong(User::getId))
				.map(User::getId);
	}

	@Transactional
	public void recordAutoAssign(Long ticketId, Long assigneeId) {
		auditLogService.recordSystemAction(
				AuditAction.AUTO_ASSIGN,
				AuditEntityType.TICKET,
				ticketId,
				Map.of("assigneeId", assigneeId));
	}

	public List<WorkloadEntryResponse> getProjectWorkload(Long projectId) {
		return projectMemberRepository.findByProjectId(projectId).stream()
				.map(ProjectMember::getUserId)
				.map(userRepository::findById)
				.flatMap(Optional::stream)
				.filter(user -> user.getRole() == UserRole.DEVELOPER)
				.map(user -> new WorkloadEntryResponse(
						user.getId(),
						user.getUsername(),
						countOpenTickets(projectId, user.getId())))
				.sorted(Comparator
						.comparingLong(WorkloadEntryResponse::openTicketCount)
						.thenComparingLong(WorkloadEntryResponse::userId))
				.toList();
	}

	private long countOpenTickets(Long projectId, Long userId) {
		return ticketRepository.countOpenTicketsForUserInProject(projectId, userId, TicketStatus.DONE);
	}
}

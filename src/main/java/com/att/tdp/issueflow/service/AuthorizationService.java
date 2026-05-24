package com.att.tdp.issueflow.service;

import com.att.tdp.issueflow.domain.Attachment;
import com.att.tdp.issueflow.domain.Comment;
import com.att.tdp.issueflow.domain.Project;
import com.att.tdp.issueflow.domain.Ticket;
import com.att.tdp.issueflow.domain.User;
import com.att.tdp.issueflow.exception.ForbiddenException;
import com.att.tdp.issueflow.exception.ResourceNotFoundException;
import com.att.tdp.issueflow.repository.ProjectMemberRepository;
import com.att.tdp.issueflow.repository.ProjectRepository;
import com.att.tdp.issueflow.security.SecurityUtils;
import org.springframework.stereotype.Service;

@Service
public class AuthorizationService {

	private final ProjectRepository projectRepository;
	private final ProjectMemberRepository projectMemberRepository;

	public AuthorizationService(ProjectRepository projectRepository, ProjectMemberRepository projectMemberRepository) {
		this.projectRepository = projectRepository;
		this.projectMemberRepository = projectMemberRepository;
	}

	public User currentUser() {
		return SecurityUtils.requireCurrentUser();
	}

	public Long currentUserId() {
		return SecurityUtils.requireCurrentUserId();
	}

	public boolean isAdmin() {
		return SecurityUtils.isAdmin();
	}

	public boolean isProjectMember(Long projectId, Long userId) {
		return projectMemberRepository.existsByProjectIdAndUserId(projectId, userId);
	}

	public boolean isProjectOwner(Project project, Long userId) {
		return project.getOwnerId().equals(userId);
	}

	public boolean canAccessProject(Project project, Long userId) {
		return isAdmin() || isProjectOwner(project, userId) || isProjectMember(project.getId(), userId);
	}

	public void requireProjectVisible(Long projectId) {
		Project project = projectRepository.findByIdAndDeletedAtIsNull(projectId)
				.orElseThrow(() -> new ResourceNotFoundException("Project not found: " + projectId));
		if (!canAccessProject(project, currentUserId())) {
			throw new ResourceNotFoundException("Project not found: " + projectId);
		}
	}

	public void requireProjectOwnerOrAdmin(Long projectId) {
		Project project = projectRepository.findByIdAndDeletedAtIsNull(projectId)
				.orElseThrow(() -> new ResourceNotFoundException("Project not found: " + projectId));
		if (!isAdmin() && !isProjectOwner(project, currentUserId())) {
			throw new ForbiddenException("Only the project owner or an admin may perform this action");
		}
	}

	public void requireProjectMemberOrOwnerOrAdmin(Long projectId) {
		Project project = projectRepository.findByIdAndDeletedAtIsNull(projectId)
				.orElseThrow(() -> new ResourceNotFoundException("Project not found: " + projectId));
		if (!canAccessProject(project, currentUserId())) {
			throw new ForbiddenException("Project membership required");
		}
	}

	public void requireTicketUpdatePermission(Ticket ticket) {
		requireProjectMemberOrOwnerOrAdmin(ticket.getProjectId());
	}

	public void requireTicketDeletePermission(Ticket ticket) {
		if (isAdmin()) {
			return;
		}
		Project project = projectRepository.findById(ticket.getProjectId())
				.orElseThrow(() -> new ResourceNotFoundException("Project not found: " + ticket.getProjectId()));
		Long userId = currentUserId();
		if (isProjectOwner(project, userId)) {
			return;
		}
		if (ticket.getAssigneeId() != null && ticket.getAssigneeId().equals(userId)) {
			return;
		}
		throw new ForbiddenException("Only the project owner, admin, or assignee may delete this ticket");
	}

	public void requireCommentModifyPermission(Comment comment) {
		if (isAdmin()) {
			return;
		}
		if (!comment.getAuthorId().equals(currentUserId())) {
			throw new ForbiddenException("Only the comment author or an admin may modify this comment");
		}
	}

	public void requireAttachmentUploadPermission(Ticket ticket) {
		if (isAdmin()) {
			return;
		}
		Long userId = currentUserId();
		if (ticket.getCreatedById() != null && ticket.getCreatedById().equals(userId)) {
			return;
		}
		Project project = projectRepository.findById(ticket.getProjectId())
				.orElseThrow(() -> new ResourceNotFoundException("Project not found: " + ticket.getProjectId()));
		if (isProjectOwner(project, userId) || isProjectMember(ticket.getProjectId(), userId)) {
			return;
		}
		throw new ForbiddenException("Not allowed to upload attachments to this ticket");
	}

	public void requireAttachmentDeletePermission(Ticket ticket, Attachment attachment) {
		if (isAdmin()) {
			return;
		}
		Long userId = currentUserId();
		Project project = projectRepository.findById(ticket.getProjectId())
				.orElseThrow(() -> new ResourceNotFoundException("Project not found: " + ticket.getProjectId()));
		if (isProjectOwner(project, userId)) {
			return;
		}
		if (attachment.getUploadedById() != null && attachment.getUploadedById().equals(userId)) {
			return;
		}
		throw new ForbiddenException("Only the project owner, admin, or uploader may delete this attachment");
	}
}

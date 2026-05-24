package com.att.tdp.issueflow.service;

import com.att.tdp.issueflow.domain.AuditAction;
import com.att.tdp.issueflow.domain.AuditEntityType;
import com.att.tdp.issueflow.domain.Project;
import com.att.tdp.issueflow.domain.ProjectMember;
import com.att.tdp.issueflow.dto.CreateProjectRequest;
import com.att.tdp.issueflow.dto.ProjectResponse;
import com.att.tdp.issueflow.dto.UpdateProjectRequest;
import com.att.tdp.issueflow.exception.ConflictException;
import com.att.tdp.issueflow.exception.ForbiddenException;
import com.att.tdp.issueflow.exception.ResourceNotFoundException;
import com.att.tdp.issueflow.repository.ProjectMemberRepository;
import com.att.tdp.issueflow.repository.ProjectRepository;
import com.att.tdp.issueflow.repository.UserRepository;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class ProjectService {

	private final ProjectRepository projectRepository;
	private final ProjectMemberRepository projectMemberRepository;
	private final UserRepository userRepository;
	private final AuditLogService auditLogService;
	private final AuthorizationService authorizationService;

	public ProjectService(
			ProjectRepository projectRepository,
			ProjectMemberRepository projectMemberRepository,
			UserRepository userRepository,
			AuditLogService auditLogService,
			AuthorizationService authorizationService) {
		this.projectRepository = projectRepository;
		this.projectMemberRepository = projectMemberRepository;
		this.userRepository = userRepository;
		this.auditLogService = auditLogService;
		this.authorizationService = authorizationService;
	}

	public ProjectResponse create(CreateProjectRequest request) {
		if (!userRepository.existsById(request.ownerId())) {
			throw new ResourceNotFoundException("Owner not found: " + request.ownerId());
		}

		Long currentUserId = authorizationService.currentUserId();
		if (!authorizationService.isAdmin() && !request.ownerId().equals(currentUserId)) {
			throw new ForbiddenException("Developers can only create projects they own");
		}

		Project project = new Project();
		project.setName(request.name());
		project.setDescription(request.description());
		project.setOwnerId(request.ownerId());
		Project saved = projectRepository.save(project);

		projectMemberRepository.save(new ProjectMember(saved.getId(), saved.getOwnerId()));

		auditLogService.recordUserAction(AuditAction.CREATE, AuditEntityType.PROJECT, saved.getId(), Map.of(
				"name", saved.getName(),
				"ownerId", saved.getOwnerId()));
		return ProjectResponse.from(saved);
	}

	public ProjectResponse update(Long projectId, UpdateProjectRequest request) {
		request.validate();
		authorizationService.requireProjectOwnerOrAdmin(projectId);
		Project project = findActiveProject(projectId);

		Map<String, Object> changes = new HashMap<>();
		if (request.name() != null) {
			changes.put("name", request.name());
			project.setName(request.name());
		}
		if (request.description() != null) {
			changes.put("description", request.description());
			project.setDescription(request.description());
		}
		if (request.ownerId() != null) {
			if (!userRepository.existsById(request.ownerId())) {
				throw new ResourceNotFoundException("Owner not found: " + request.ownerId());
			}
			changes.put("ownerId", request.ownerId());
			project.setOwnerId(request.ownerId());
			ensureProjectMember(projectId, request.ownerId());
		}

		Project saved = projectRepository.save(project);
		auditLogService.recordUserAction(AuditAction.UPDATE, AuditEntityType.PROJECT, saved.getId(), changes);
		return ProjectResponse.from(saved);
	}

	public void softDelete(Long projectId) {
		authorizationService.requireProjectOwnerOrAdmin(projectId);
		Project project = findActiveProject(projectId);
		project.setDeletedAt(Instant.now());
		projectRepository.save(project);
		auditLogService.recordUserAction(AuditAction.DELETE, AuditEntityType.PROJECT, projectId, Map.of());
	}

	public ProjectResponse restore(Long projectId) {
		Project project = projectRepository.findById(projectId)
				.filter(p -> p.getDeletedAt() != null)
				.orElseThrow(() -> new ResourceNotFoundException("Deleted project not found: " + projectId));
		project.setDeletedAt(null);
		Project saved = projectRepository.save(project);
		auditLogService.recordUserAction(AuditAction.RESTORE, AuditEntityType.PROJECT, projectId, Map.of());
		return ProjectResponse.from(saved);
	}

	public void addMember(Long projectId, Long userId) {
		authorizationService.requireProjectOwnerOrAdmin(projectId);
		findActiveProject(projectId);
		if (!userRepository.existsById(userId)) {
			throw new ResourceNotFoundException("User not found: " + userId);
		}
		if (projectMemberRepository.existsByProjectIdAndUserId(projectId, userId)) {
			throw new ConflictException("User is already a member of this project");
		}
		projectMemberRepository.save(new ProjectMember(projectId, userId));
	}

	public void removeMember(Long projectId, Long userId) {
		authorizationService.requireProjectOwnerOrAdmin(projectId);
		Project project = findActiveProject(projectId);
		if (project.getOwnerId().equals(userId)) {
			throw new ConflictException("Cannot remove project owner; transfer ownership first");
		}
		if (!projectMemberRepository.existsByProjectIdAndUserId(projectId, userId)) {
			throw new ResourceNotFoundException("User is not a member of this project");
		}
		projectMemberRepository.deleteByProjectIdAndUserId(projectId, userId);
	}

	@Transactional(readOnly = true)
	public List<ProjectResponse> findAllActive() {
		if (authorizationService.isAdmin()) {
			return projectRepository.findByDeletedAtIsNull().stream().map(ProjectResponse::from).toList();
		}

		Long userId = authorizationService.currentUserId();
		Set<Long> projectIds = new LinkedHashSet<>();
		projectRepository.findByOwnerIdAndDeletedAtIsNull(userId).forEach(p -> projectIds.add(p.getId()));
		projectMemberRepository.findByUserId(userId).forEach(m -> projectIds.add(m.getProjectId()));

		List<ProjectResponse> projects = new ArrayList<>();
		for (Long projectId : projectIds) {
			projectRepository.findByIdAndDeletedAtIsNull(projectId)
					.ifPresent(project -> projects.add(ProjectResponse.from(project)));
		}
		return projects;
	}

	@Transactional(readOnly = true)
	public List<ProjectResponse> findAllDeleted() {
		return projectRepository.findByDeletedAtIsNotNull().stream().map(ProjectResponse::from).toList();
	}

	@Transactional(readOnly = true)
	public ProjectResponse findById(Long projectId) {
		authorizationService.requireProjectVisible(projectId);
		return ProjectResponse.from(findActiveProject(projectId));
	}

	@Transactional(readOnly = true)
	public Project findActiveEntity(Long projectId) {
		return findActiveProject(projectId);
	}

	private Project findActiveProject(Long projectId) {
		return projectRepository.findByIdAndDeletedAtIsNull(projectId)
				.orElseThrow(() -> new ResourceNotFoundException("Project not found: " + projectId));
	}

	private void ensureProjectMember(Long projectId, Long userId) {
		if (!projectMemberRepository.existsByProjectIdAndUserId(projectId, userId)) {
			projectMemberRepository.save(new ProjectMember(projectId, userId));
		}
	}
}

package com.att.tdp.issueflow.service;

import com.att.tdp.issueflow.domain.AuditAction;
import com.att.tdp.issueflow.domain.AuditEntityType;
import com.att.tdp.issueflow.domain.Project;
import com.att.tdp.issueflow.domain.ProjectMember;
import com.att.tdp.issueflow.dto.CreateProjectRequest;
import com.att.tdp.issueflow.dto.ProjectResponse;
import com.att.tdp.issueflow.dto.UpdateProjectRequest;
import com.att.tdp.issueflow.exception.ResourceNotFoundException;
import com.att.tdp.issueflow.repository.ProjectMemberRepository;
import com.att.tdp.issueflow.repository.ProjectRepository;
import com.att.tdp.issueflow.repository.UserRepository;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class ProjectService {

	private final ProjectRepository projectRepository;
	private final ProjectMemberRepository projectMemberRepository;
	private final UserRepository userRepository;
	private final AuditLogService auditLogService;

	public ProjectService(
			ProjectRepository projectRepository,
			ProjectMemberRepository projectMemberRepository,
			UserRepository userRepository,
			AuditLogService auditLogService) {
		this.projectRepository = projectRepository;
		this.projectMemberRepository = projectMemberRepository;
		this.userRepository = userRepository;
		this.auditLogService = auditLogService;
	}

	public ProjectResponse create(CreateProjectRequest request) {
		if (!userRepository.existsById(request.ownerId())) {
			throw new ResourceNotFoundException("Owner not found: " + request.ownerId());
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

		Project saved = projectRepository.save(project);
		auditLogService.recordUserAction(AuditAction.UPDATE, AuditEntityType.PROJECT, saved.getId(), changes);
		return ProjectResponse.from(saved);
	}

	public void softDelete(Long projectId) {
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

	@Transactional(readOnly = true)
	public List<ProjectResponse> findAllActive() {
		return projectRepository.findByDeletedAtIsNull().stream().map(ProjectResponse::from).toList();
	}

	@Transactional(readOnly = true)
	public List<ProjectResponse> findAllDeleted() {
		return projectRepository.findByDeletedAtIsNotNull().stream().map(ProjectResponse::from).toList();
	}

	@Transactional(readOnly = true)
	public ProjectResponse findById(Long projectId) {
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
}

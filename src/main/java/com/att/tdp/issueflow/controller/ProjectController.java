package com.att.tdp.issueflow.controller;

import com.att.tdp.issueflow.dto.AddProjectMemberRequest;
import com.att.tdp.issueflow.dto.CreateProjectRequest;
import com.att.tdp.issueflow.dto.ProjectResponse;
import com.att.tdp.issueflow.dto.UpdateProjectRequest;
import com.att.tdp.issueflow.dto.WorkloadEntryResponse;
import com.att.tdp.issueflow.service.AutoAssignmentService;
import com.att.tdp.issueflow.service.ProjectService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/projects")
public class ProjectController {

	private final ProjectService projectService;
	private final AutoAssignmentService autoAssignmentService;

	public ProjectController(ProjectService projectService, AutoAssignmentService autoAssignmentService) {
		this.projectService = projectService;
		this.autoAssignmentService = autoAssignmentService;
	}

	@GetMapping
	public List<ProjectResponse> getAllProjects() {
		return projectService.findAllActive();
	}

	@GetMapping("/{projectId}")
	public ProjectResponse getProject(@PathVariable Long projectId) {
		return projectService.findById(projectId);
	}

	@GetMapping("/{projectId}/workload")
	public List<WorkloadEntryResponse> getProjectWorkload(@PathVariable Long projectId) {
		projectService.findActiveEntity(projectId);
		return autoAssignmentService.getProjectWorkload(projectId);
	}

	@PostMapping
	public ProjectResponse createProject(@Valid @RequestBody CreateProjectRequest request) {
		return projectService.create(request);
	}

	@PatchMapping("/{projectId}")
	public ProjectResponse updateProject(@PathVariable Long projectId, @RequestBody UpdateProjectRequest request) {
		return projectService.update(projectId, request);
	}

	@DeleteMapping("/{projectId}")
	public void deleteProject(@PathVariable Long projectId) {
		projectService.softDelete(projectId);
	}

	@PostMapping("/{projectId}/members")
	public void addMember(@PathVariable Long projectId, @Valid @RequestBody AddProjectMemberRequest request) {
		projectService.addMember(projectId, request.userId());
	}

	@DeleteMapping("/{projectId}/members/{userId}")
	public void removeMember(@PathVariable Long projectId, @PathVariable Long userId) {
		projectService.removeMember(projectId, userId);
	}

	@PreAuthorize("hasRole('ADMIN')")
	@GetMapping("/deleted")
	public List<ProjectResponse> getDeletedProjects() {
		return projectService.findAllDeleted();
	}

	@PreAuthorize("hasRole('ADMIN')")
	@PostMapping("/{projectId}/restore")
	public ProjectResponse restoreProject(@PathVariable Long projectId) {
		return projectService.restore(projectId);
	}
}

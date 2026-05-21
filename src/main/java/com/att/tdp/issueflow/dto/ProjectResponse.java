package com.att.tdp.issueflow.dto;

import com.att.tdp.issueflow.domain.Project;

public record ProjectResponse(Long id, String name, String description, Long ownerId) {

	public static ProjectResponse from(Project project) {
		return new ProjectResponse(project.getId(), project.getName(), project.getDescription(), project.getOwnerId());
	}
}

package com.att.tdp.issueflow.dto;

public record UpdateProjectRequest(String name, String description, Long ownerId) {

	public boolean hasUpdates() {
		return name != null || description != null || ownerId != null;
	}

	public void validate() {
		if (!hasUpdates()) {
			throw new IllegalArgumentException("At least one field must be provided");
		}
	}
}

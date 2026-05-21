package com.att.tdp.issueflow.dto;

public record UpdateCommentRequest(String content, Long version) {

	public void validate() {
		if (content == null) {
			throw new IllegalArgumentException("content is required");
		}
		if (version == null) {
			throw new IllegalArgumentException("version is required");
		}
	}
}

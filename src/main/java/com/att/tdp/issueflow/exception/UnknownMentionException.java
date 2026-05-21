package com.att.tdp.issueflow.exception;

import java.util.List;

public class UnknownMentionException extends RuntimeException {

	private final List<String> unknownUsernames;

	public UnknownMentionException(List<String> unknownUsernames) {
		super("Unknown usernames: " + String.join(", ", unknownUsernames));
		this.unknownUsernames = unknownUsernames;
	}

	public List<String> getUnknownUsernames() {
		return unknownUsernames;
	}
}

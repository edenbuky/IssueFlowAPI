package com.att.tdp.issueflow.exception;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ErrorResponse(int status, String error, Object message, Instant timestamp) {

	public static ErrorResponse of(int status, String error, Object message) {
		return new ErrorResponse(status, error, message, Instant.now());
	}
}

package com.att.tdp.issueflow.dto;

import jakarta.validation.constraints.NotNull;

public record CreateTicketDependencyRequest(@NotNull Long blockedBy) {
}

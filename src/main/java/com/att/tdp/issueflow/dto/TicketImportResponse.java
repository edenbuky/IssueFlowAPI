package com.att.tdp.issueflow.dto;

import java.util.List;

public record TicketImportResponse(int created, int failed, List<String> errors, List<String> warnings) {
}

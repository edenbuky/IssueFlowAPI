package com.att.tdp.issueflow.controller;

import com.att.tdp.issueflow.dto.CreateTicketRequest;
import com.att.tdp.issueflow.dto.TicketImportResponse;
import com.att.tdp.issueflow.dto.TicketResponse;
import com.att.tdp.issueflow.dto.UpdateTicketRequest;
import com.att.tdp.issueflow.service.TicketCsvService;
import com.att.tdp.issueflow.service.TicketService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/tickets")
public class TicketController {

	private final TicketService ticketService;
	private final TicketCsvService ticketCsvService;

	public TicketController(TicketService ticketService, TicketCsvService ticketCsvService) {
		this.ticketService = ticketService;
		this.ticketCsvService = ticketCsvService;
	}

	@GetMapping
	public List<TicketResponse> getTicketsByProject(@RequestParam Long projectId) {
		return ticketService.findByProject(projectId);
	}

	@GetMapping("/export")
	public ResponseEntity<byte[]> exportTickets(@RequestParam Long projectId) {
		byte[] csv = ticketCsvService.exportProjectTickets(projectId);
		return ResponseEntity.ok()
				.header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"tickets.csv\"")
				.contentType(MediaType.parseMediaType("text/csv"))
				.body(csv);
	}

	@PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	public TicketImportResponse importTickets(
			@RequestParam Long projectId,
			@RequestParam("file") MultipartFile file) {
		return ticketCsvService.importTickets(projectId, file);
	}

	@GetMapping("/{ticketId}")
	public TicketResponse getTicket(@PathVariable Long ticketId) {
		return ticketService.findById(ticketId);
	}

	@PostMapping
	public TicketResponse createTicket(@Valid @RequestBody CreateTicketRequest request) {
		return ticketService.create(request);
	}

	@PatchMapping("/{ticketId}")
	public TicketResponse updateTicket(@PathVariable Long ticketId, @RequestBody UpdateTicketRequest request) {
		return ticketService.update(ticketId, request);
	}

	@DeleteMapping("/{ticketId}")
	public void deleteTicket(@PathVariable Long ticketId) {
		ticketService.softDelete(ticketId);
	}

	@PreAuthorize("hasRole('ADMIN')")
	@GetMapping("/deleted")
	public List<TicketResponse> getDeletedTickets(@RequestParam Long projectId) {
		return ticketService.findDeletedByProject(projectId);
	}

	@PreAuthorize("hasRole('ADMIN')")
	@PostMapping("/{ticketId}/restore")
	public TicketResponse restoreTicket(@PathVariable Long ticketId) {
		return ticketService.restore(ticketId);
	}
}

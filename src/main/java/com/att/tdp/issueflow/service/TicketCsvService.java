package com.att.tdp.issueflow.service;

import com.att.tdp.issueflow.domain.Ticket;
import com.att.tdp.issueflow.domain.TicketPriority;
import com.att.tdp.issueflow.domain.TicketStatus;
import com.att.tdp.issueflow.domain.TicketType;
import com.att.tdp.issueflow.dto.CreateTicketRequest;
import com.att.tdp.issueflow.dto.TicketImportResponse;
import com.att.tdp.issueflow.repository.TicketRepository;
import com.att.tdp.issueflow.security.SecurityUtils;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
@Transactional
public class TicketCsvService {

	static final String[] HEADERS = {"id", "title", "description", "status", "priority", "type", "assigneeId"};

	private final TicketRepository ticketRepository;
	private final ProjectService projectService;
	private final TicketService ticketService;

	public TicketCsvService(
			TicketRepository ticketRepository,
			ProjectService projectService,
			TicketService ticketService) {
		this.ticketRepository = ticketRepository;
		this.projectService = projectService;
		this.ticketService = ticketService;
	}

	@Transactional(readOnly = true)
	public byte[] exportProjectTickets(Long projectId) {
		projectService.findActiveEntity(projectId);
		List<Ticket> tickets = ticketRepository.findByProjectIdAndDeletedAtIsNull(projectId);

		try (StringWriter writer = new StringWriter();
				CSVPrinter printer = new CSVPrinter(writer, CSVFormat.DEFAULT.builder()
						.setHeader(HEADERS)
						.build())) {
			for (Ticket ticket : tickets) {
				printer.printRecord(
						ticket.getId(),
						ticket.getTitle(),
						ticket.getDescription(),
						ticket.getStatus().name(),
						ticket.getPriority().name(),
						ticket.getType().name(),
						ticket.getAssigneeId());
			}
			printer.flush();
			return writer.toString().getBytes(StandardCharsets.UTF_8);
		}
		catch (IOException ex) {
			throw new IllegalStateException("Failed to export tickets", ex);
		}
	}

	public TicketImportResponse importTickets(Long projectId, MultipartFile file) {
		projectService.findActiveEntity(projectId);

		if (file == null || file.isEmpty()) {
			throw new IllegalArgumentException("CSV file is required");
		}

		int created = 0;
		int failed = 0;
		List<String> errors = new ArrayList<>();
		List<String> warnings = new ArrayList<>();
		Long importedByUserId = SecurityUtils.requireCurrentUserId();

		try (CSVParser parser = CSVParser.parse(
				new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8),
				CSVFormat.DEFAULT.builder().setHeader(HEADERS).setSkipHeaderRecord(true).build())) {
			for (CSVRecord record : parser) {
				long rowNumber = record.getRecordNumber() + 1;
				try {
					Long assigneeId = parseOptionalLong(record, "assigneeId");
					if (assigneeId != null) {
						final Long rowAssigneeId = assigneeId;
						var warning = ticketService.validateAssigneeForImport(projectId, rowAssigneeId);
						if (warning.isPresent()) {
							warnings.add("Row " + rowNumber + ": " + warning.get());
							assigneeId = null;
						}
					}

					CreateTicketRequest request = toCreateRequest(projectId, record, assigneeId);
					ticketService.createForImport(request, importedByUserId);
					created++;
				}
				catch (RuntimeException ex) {
					failed++;
					errors.add("Row " + rowNumber + ": " + ex.getMessage());
				}
			}
		}
		catch (IOException ex) {
			throw new IllegalStateException("Failed to read CSV file", ex);
		}

		return new TicketImportResponse(created, failed, errors, warnings);
	}

	private CreateTicketRequest toCreateRequest(Long projectId, CSVRecord record, Long assigneeId) {
		String title = requiredField(record, "title");
		TicketPriority priority = parseEnum(record, "priority", TicketPriority.class);
		TicketType type = parseEnum(record, "type", TicketType.class);
		String description = optionalField(record, "description");
		TicketStatus status = parseOptionalStatus(record);

		return new CreateTicketRequest(
				title,
				description,
				status,
				priority,
				type,
				projectId,
				assigneeId,
				null);
	}

	private TicketStatus parseOptionalStatus(CSVRecord record) {
		if (!record.isMapped("status") || record.get("status").isBlank()) {
			return TicketStatus.TODO;
		}
		String value = record.get("status").trim().toUpperCase();
		try {
			return TicketStatus.valueOf(value);
		}
		catch (IllegalArgumentException ex) {
			throw new IllegalArgumentException("Invalid status: " + record.get("status"));
		}
	}

	private String requiredField(CSVRecord record, String name) {
		if (!record.isMapped(name) || record.get(name).isBlank()) {
			throw new IllegalArgumentException(name + " is required");
		}
		return record.get(name).trim();
	}

	private String optionalField(CSVRecord record, String name) {
		if (!record.isMapped(name) || record.get(name).isBlank()) {
			return null;
		}
		return record.get(name);
	}

	private Long parseOptionalLong(CSVRecord record, String name) {
		if (!record.isMapped(name) || record.get(name).isBlank()) {
			return null;
		}
		try {
			return Long.parseLong(record.get(name).trim());
		}
		catch (NumberFormatException ex) {
			throw new IllegalArgumentException("Invalid " + name + ": " + record.get(name));
		}
	}

	private <E extends Enum<E>> E parseEnum(CSVRecord record, String name, Class<E> enumType) {
		String value = requiredField(record, name);
		try {
			return Enum.valueOf(enumType, value.trim().toUpperCase());
		}
		catch (IllegalArgumentException ex) {
			throw new IllegalArgumentException("Invalid " + name + ": " + value);
		}
	}
}

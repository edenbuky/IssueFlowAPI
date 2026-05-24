package com.att.tdp.issueflow.service;

import com.att.tdp.issueflow.config.AppProperties;
import com.att.tdp.issueflow.domain.Attachment;
import com.att.tdp.issueflow.domain.AuditAction;
import com.att.tdp.issueflow.domain.AuditEntityType;
import com.att.tdp.issueflow.domain.Ticket;
import com.att.tdp.issueflow.dto.AttachmentResponse;
import com.att.tdp.issueflow.exception.ResourceNotFoundException;
import com.att.tdp.issueflow.repository.AttachmentRepository;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
@Transactional
public class AttachmentService {

	private static final Set<String> ALLOWED_CONTENT_TYPES = Set.of(
			"image/png",
			"image/jpeg",
			"application/pdf",
			"text/plain");
	private static final long MAX_FILE_SIZE_BYTES = 10L * 1024 * 1024;

	private final AttachmentRepository attachmentRepository;
	private final TicketService ticketService;
	private final AuditLogService auditLogService;
	private final AuthorizationService authorizationService;
	private final Path uploadsDir;

	public AttachmentService(
			AttachmentRepository attachmentRepository,
			TicketService ticketService,
			AuditLogService auditLogService,
			AuthorizationService authorizationService,
			AppProperties appProperties) {
		this.attachmentRepository = attachmentRepository;
		this.ticketService = ticketService;
		this.auditLogService = auditLogService;
		this.authorizationService = authorizationService;
		this.uploadsDir = Paths.get(appProperties.uploads().dir()).toAbsolutePath().normalize();
	}

	public AttachmentResponse upload(Long ticketId, MultipartFile file) {
		Ticket ticket = ticketService.findActiveEntity(ticketId);
		authorizationService.requireAttachmentUploadPermission(ticket);
		validateFile(file);

		String filename = sanitizeFilename(file.getOriginalFilename());
		Path destination = uploadsDir.resolve(UUID.randomUUID() + "_" + filename);

		try {
			Files.createDirectories(uploadsDir);
			file.transferTo(destination);
		}
		catch (IOException ex) {
			throw new IllegalStateException("Failed to store attachment", ex);
		}

		Attachment attachment = new Attachment();
		attachment.setTicketId(ticketId);
		attachment.setFilename(filename);
		attachment.setContentType(file.getContentType());
		attachment.setFilePath(destination.toString());
		attachment.setUploadedById(authorizationService.currentUserId());
		Attachment saved = attachmentRepository.save(attachment);

		auditLogService.recordUserAction(
				AuditAction.CREATE,
				AuditEntityType.ATTACHMENT,
				saved.getId(),
				Map.of("ticketId", ticketId, "filename", filename, "contentType", file.getContentType()));

		return AttachmentResponse.from(saved);
	}

	public void delete(Long ticketId, Long attachmentId) {
		Ticket ticket = ticketService.findActiveEntity(ticketId);
		Attachment attachment = attachmentRepository.findByIdAndTicketId(attachmentId, ticketId)
				.orElseThrow(() -> new ResourceNotFoundException("Attachment not found: " + attachmentId));
		authorizationService.requireAttachmentDeletePermission(ticket, attachment);

		deleteFileQuietly(Paths.get(attachment.getFilePath()));
		attachmentRepository.delete(attachment);

		auditLogService.recordUserAction(
				AuditAction.DELETE,
				AuditEntityType.ATTACHMENT,
				attachmentId,
				Map.of("ticketId", ticketId, "filename", attachment.getFilename()));
	}

	private void validateFile(MultipartFile file) {
		if (file == null || file.isEmpty()) {
			throw new IllegalArgumentException("File is required");
		}
		if (file.getSize() > MAX_FILE_SIZE_BYTES) {
			throw new IllegalArgumentException("File exceeds maximum size of 10 MB");
		}
		String contentType = file.getContentType();
		if (contentType == null || !ALLOWED_CONTENT_TYPES.contains(contentType)) {
			throw new IllegalArgumentException("Content type not allowed: " + contentType);
		}
	}

	private String sanitizeFilename(String originalFilename) {
		if (originalFilename == null || originalFilename.isBlank()) {
			return "upload";
		}
		return Paths.get(originalFilename).getFileName().toString();
	}

	private void deleteFileQuietly(Path path) {
		try {
			Files.deleteIfExists(path);
		}
		catch (IOException ex) {
			throw new IllegalStateException("Failed to delete attachment file", ex);
		}
	}
}

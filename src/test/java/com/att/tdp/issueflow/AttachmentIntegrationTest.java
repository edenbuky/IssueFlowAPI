package com.att.tdp.issueflow;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MvcResult;
import com.att.tdp.issueflow.repository.AttachmentRepository;

class AttachmentIntegrationTest extends AbstractIntegrationTest {

	@Autowired
	private AttachmentRepository attachmentRepository;

	@Test
	void canUploadAttachmentAndReturnsMetadata() throws Exception {
		AuthContext admin = registerAdmin();
		JsonNode project = createProject(admin.token(), admin.userId(), "Attach-" + uniqueId());
		JsonNode ticket = createTicket(admin.token(), project.get("id").asLong(), "Ticket-" + uniqueId());
		long ticketId = ticket.get("id").asLong();

		MockMultipartFile file = new MockMultipartFile(
				"file",
				"screenshot.png",
				"image/png",
				"png-bytes".getBytes());

		mockMvc.perform(multipart("/tickets/" + ticketId + "/attachments")
						.file(file)
						.header("Authorization", "Bearer " + admin.token()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.id").isNumber())
				.andExpect(jsonPath("$.ticketId").value(ticketId))
				.andExpect(jsonPath("$.filename").value("screenshot.png"))
				.andExpect(jsonPath("$.contentType").value("image/png"));
	}

	@Test
	void rejectsDisallowedContentType() throws Exception {
		AuthContext admin = registerAdmin();
		JsonNode project = createProject(admin.token(), admin.userId(), "Type-" + uniqueId());
		JsonNode ticket = createTicket(admin.token(), project.get("id").asLong(), "Ticket-" + uniqueId());

		MockMultipartFile file = new MockMultipartFile(
				"file",
				"script.exe",
				"application/octet-stream",
				"bad".getBytes());

		mockMvc.perform(multipart("/tickets/" + ticket.get("id").asLong() + "/attachments")
						.file(file)
						.header("Authorization", "Bearer " + admin.token()))
				.andExpect(status().isBadRequest());
	}

	@Test
	void rejectsOversizeFile() throws Exception {
		AuthContext admin = registerAdmin();
		JsonNode project = createProject(admin.token(), admin.userId(), "Size-" + uniqueId());
		JsonNode ticket = createTicket(admin.token(), project.get("id").asLong(), "Ticket-" + uniqueId());

		byte[] oversized = new byte[(10 * 1024 * 1024) + 1];
		MockMultipartFile file = new MockMultipartFile(
				"file",
				"large.png",
				"image/png",
				oversized);

		mockMvc.perform(multipart("/tickets/" + ticket.get("id").asLong() + "/attachments")
						.file(file)
						.header("Authorization", "Bearer " + admin.token()))
				.andExpect(status().isBadRequest());
	}

	@Test
	void deleteRemovesAttachmentFromDiskAndDatabase() throws Exception {
		AuthContext admin = registerAdmin();
		JsonNode project = createProject(admin.token(), admin.userId(), "Del-" + uniqueId());
		JsonNode ticket = createTicket(admin.token(), project.get("id").asLong(), "Ticket-" + uniqueId());
		long ticketId = ticket.get("id").asLong();

		MockMultipartFile file = new MockMultipartFile(
				"file",
				"notes.txt",
				"text/plain",
				"hello".getBytes());

		MvcResult uploadResult = mockMvc.perform(multipart("/tickets/" + ticketId + "/attachments")
						.file(file)
						.header("Authorization", "Bearer " + admin.token()))
				.andExpect(status().isOk())
				.andReturn();

		JsonNode response = objectMapper.readTree(uploadResult.getResponse().getContentAsString());
		long attachmentId = response.get("id").asLong();
		String filePath = attachmentRepository.findById(attachmentId).orElseThrow().getFilePath();
		assertTrue(Files.exists(Path.of(filePath)));

		mockMvc.perform(delete("/tickets/" + ticketId + "/attachments/" + attachmentId)
						.header("Authorization", "Bearer " + admin.token()))
				.andExpect(status().isOk());

		assertFalse(Files.exists(Path.of(filePath)));
		assertTrue(attachmentRepository.findById(attachmentId).isEmpty());
	}

	@Test
	void attachmentCreateAndDeleteAreAudited() throws Exception {
		AuthContext admin = registerAdmin();
		JsonNode project = createProject(admin.token(), admin.userId(), "Audit-" + uniqueId());
		JsonNode ticket = createTicket(admin.token(), project.get("id").asLong(), "Ticket-" + uniqueId());
		long ticketId = ticket.get("id").asLong();

		MockMultipartFile file = new MockMultipartFile(
				"file",
				"doc.pdf",
				"application/pdf",
				"pdf".getBytes());

		MvcResult uploadResult = mockMvc.perform(multipart("/tickets/" + ticketId + "/attachments")
						.file(file)
						.header("Authorization", "Bearer " + admin.token()))
				.andExpect(status().isOk())
				.andReturn();

		long attachmentId = objectMapper.readTree(uploadResult.getResponse().getContentAsString())
				.get("id").asLong();

		mockMvc.perform(get("/audit-logs")
						.header("Authorization", "Bearer " + admin.token())
						.param("entityType", "ATTACHMENT")
						.param("action", "CREATE"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].entityType").value("ATTACHMENT"))
				.andExpect(jsonPath("$[0].action").value("CREATE"));

		mockMvc.perform(delete("/tickets/" + ticketId + "/attachments/" + attachmentId)
						.header("Authorization", "Bearer " + admin.token()))
				.andExpect(status().isOk());

		mockMvc.perform(get("/audit-logs")
						.header("Authorization", "Bearer " + admin.token())
						.param("entityType", "ATTACHMENT")
						.param("action", "DELETE"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].entityType").value("ATTACHMENT"))
				.andExpect(jsonPath("$[0].action").value("DELETE"));
	}
}

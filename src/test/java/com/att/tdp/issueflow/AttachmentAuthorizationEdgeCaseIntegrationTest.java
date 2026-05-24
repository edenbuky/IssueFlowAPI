package com.att.tdp.issueflow;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

class AttachmentAuthorizationEdgeCaseIntegrationTest extends AbstractIntegrationTest {

	@Test
	void ticketCreatorCanUploadWithoutProjectMembership() throws Exception {
		AuthContext owner = registerDeveloper();
		AuthContext creator = registerDeveloper();
		JsonNode project = createProject(owner.token(), owner.userId(), "AttachCreator-" + uniqueId());
		long projectId = project.get("id").asLong();

		JsonNode ticket = createTicketAsUser(creator, projectId, "CreatorUpload-" + uniqueId());

		mockMvc.perform(multipart("/tickets/" + ticket.get("id").asLong() + "/attachments")
						.file(textAttachment("notes.txt", "hello".getBytes()))
						.header("Authorization", "Bearer " + creator.token()))
				.andExpect(status().isOk());
	}

	@Test
	void nonMemberNonCreatorCannotUploadAttachment() throws Exception {
		AuthContext owner = registerDeveloper();
		AuthContext outsider = registerDeveloper();
		JsonNode project = createProject(owner.token(), owner.userId(), "AttachForbidden-" + uniqueId());
		JsonNode ticket = createTicket(owner.token(), project.get("id").asLong(), "Ticket-" + uniqueId());

		mockMvc.perform(multipart("/tickets/" + ticket.get("id").asLong() + "/attachments")
						.file(textAttachment("notes.txt", "hello".getBytes()))
						.header("Authorization", "Bearer " + outsider.token()))
				.andExpect(status().isForbidden());
	}

	@Test
	void uploaderCanDeleteOwnAttachment() throws Exception {
		AuthContext owner = registerDeveloper();
		JsonNode project = createProject(owner.token(), owner.userId(), "AttachDel-" + uniqueId());
		JsonNode ticket = createTicket(owner.token(), project.get("id").asLong(), "Ticket-" + uniqueId());
		long ticketId = ticket.get("id").asLong();

		MvcResult upload = mockMvc.perform(multipart("/tickets/" + ticketId + "/attachments")
						.file(textAttachment("notes.txt", "hello".getBytes()))
						.header("Authorization", "Bearer " + owner.token()))
				.andExpect(status().isOk())
				.andReturn();

		long attachmentId = objectMapper.readTree(upload.getResponse().getContentAsString()).get("id").asLong();

		mockMvc.perform(delete("/tickets/" + ticketId + "/attachments/" + attachmentId)
						.header("Authorization", "Bearer " + owner.token()))
				.andExpect(status().isOk());
	}

	@Test
	void nonUploaderNonOwnerCannotDeleteAttachment() throws Exception {
		AuthContext owner = registerDeveloper();
		AuthContext member = registerDeveloper();
		AuthContext otherMember = registerDeveloper();
		JsonNode project = createProject(owner.token(), owner.userId(), "AttachDelAuth-" + uniqueId());
		long projectId = project.get("id").asLong();
		addProjectMember(owner.token(), projectId, member.userId());
		addProjectMember(owner.token(), projectId, otherMember.userId());
		JsonNode ticket = createTicket(owner.token(), projectId, "Ticket-" + uniqueId());
		long ticketId = ticket.get("id").asLong();

		MvcResult upload = mockMvc.perform(multipart("/tickets/" + ticketId + "/attachments")
						.file(textAttachment("notes.txt", "hello".getBytes()))
						.header("Authorization", "Bearer " + member.token()))
				.andExpect(status().isOk())
				.andReturn();

		long attachmentId = objectMapper.readTree(upload.getResponse().getContentAsString()).get("id").asLong();

		mockMvc.perform(delete("/tickets/" + ticketId + "/attachments/" + attachmentId)
						.header("Authorization", "Bearer " + otherMember.token()))
				.andExpect(status().isForbidden());
	}

	private JsonNode createTicketAsUser(AuthContext user, long projectId, String title) throws Exception {
		MvcResult result = mockMvc.perform(post("/tickets")
						.header("Authorization", "Bearer " + user.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "title": "%s",
								  "description": "Created by non-member",
								  "priority": "HIGH",
								  "type": "BUG",
								  "projectId": %d
								}
								""".formatted(title, projectId)))
				.andExpect(status().isOk())
				.andReturn();
		return objectMapper.readTree(result.getResponse().getContentAsString());
	}
}

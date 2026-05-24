package com.att.tdp.issueflow;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

class TicketLifecycleIntegrationTest extends AbstractIntegrationTest {

	@Test
	void createsTicketInTodoStatus() throws Exception {
		AuthContext admin = registerAdmin();
		JsonNode project = createProject(admin.token(), admin.userId(), "TicketProj-" + uniqueId());
		JsonNode ticket = createTicket(admin.token(), project.get("id").asLong(), "Bug-" + uniqueId());

		mockMvc.perform(get("/tickets/" + ticket.get("id").asLong())
						.header("Authorization", "Bearer " + admin.token()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("TODO"))
				.andExpect(jsonPath("$.isOverdue").value(false));
	}

	@Test
	void rejectsBackwardStatusTransition() throws Exception {
		AuthContext admin = registerAdmin();
		JsonNode project = createProject(admin.token(), admin.userId(), "Life-" + uniqueId());
		JsonNode ticket = createTicket(admin.token(), project.get("id").asLong(), "Life-" + uniqueId());
		long ticketId = ticket.get("id").asLong();
		long version = ticket.get("version").asLong();

		// TODO -> IN_PROGRESS
		JsonNode inProgress = patchTicket(admin.token(), ticketId, version, "IN_PROGRESS", null);
		version = inProgress.get("version").asLong();

		mockMvc.perform(patch("/tickets/" + ticketId)
						.header("Authorization", "Bearer " + admin.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{ "status": "TODO", "version": %d }
								""".formatted(version)))
				.andExpect(status().isBadRequest());
	}

	@Test
	void doneTicketCannotBeUpdated() throws Exception {
		AuthContext admin = registerAdmin();
		JsonNode project = createProject(admin.token(), admin.userId(), "Done-" + uniqueId());
		JsonNode ticket = createTicket(admin.token(), project.get("id").asLong(), "Done-" + uniqueId());
		long ticketId = ticket.get("id").asLong();
		long version = ticket.get("version").asLong();

		version = patchTicket(admin.token(), ticketId, version, "IN_PROGRESS", null).get("version").asLong();
		version = patchTicket(admin.token(), ticketId, version, "IN_REVIEW", null).get("version").asLong();
		JsonNode done = patchTicket(admin.token(), ticketId, version, "DONE", null);
		version = done.get("version").asLong();

		mockMvc.perform(patch("/tickets/" + ticketId)
						.header("Authorization", "Bearer " + admin.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{ "title": "Changed", "version": %d }
								""".formatted(version)))
				.andExpect(status().isConflict());
	}

	@Test
	void rejectsDuplicateTicketInSameProject() throws Exception {
		AuthContext admin = registerAdmin();
		JsonNode project = createProject(admin.token(), admin.userId(), "Dup-" + uniqueId());
		long projectId = project.get("id").asLong();
		String title = "Duplicate title " + uniqueId();
		String description = "Same description";

		mockMvc.perform(post("/tickets")
						.header("Authorization", "Bearer " + admin.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "title": "%s",
								  "description": "%s",
								  "priority": "HIGH",
								  "type": "BUG",
								  "projectId": %d
								}
								""".formatted(title, description, projectId)))
				.andExpect(status().isOk());

		mockMvc.perform(post("/tickets")
						.header("Authorization", "Bearer " + admin.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "title": "%s",
								  "description": "%s",
								  "priority": "LOW",
								  "type": "FEATURE",
								  "projectId": %d
								}
								""".formatted(title, description, projectId)))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.message")
						.value("A ticket with the same title and description already exists in this project"));
	}

	@Test
	void staleVersionReturnsConflict() throws Exception {
		AuthContext admin = registerAdmin();
		JsonNode project = createProject(admin.token(), admin.userId(), "Lock-" + uniqueId());
		JsonNode ticket = createTicket(admin.token(), project.get("id").asLong(), "Lock-" + uniqueId());
		long ticketId = ticket.get("id").asLong();
		long staleVersion = ticket.get("version").asLong();

		patchTicket(admin.token(), ticketId, staleVersion, null, "First update");

		mockMvc.perform(patch("/tickets/" + ticketId)
						.header("Authorization", "Bearer " + admin.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{ "title": "Second update", "version": %d }
								""".formatted(staleVersion)))
				.andExpect(status().isConflict());
	}

	private JsonNode patchTicket(String token, long ticketId, long version, String status, String title)
			throws Exception {
		StringBuilder body = new StringBuilder("{ ");
		body.append("\"version\": ").append(version);
		if (status != null) {
			body.append(", \"status\": \"").append(status).append("\"");
		}
		if (title != null) {
			body.append(", \"title\": \"").append(title).append("\"");
		}
		body.append(" }");

		var result = mockMvc.perform(patch("/tickets/" + ticketId)
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content(body.toString()))
				.andExpect(status().isOk())
				.andReturn();
		return objectMapper.readTree(result.getResponse().getContentAsString());
	}
}

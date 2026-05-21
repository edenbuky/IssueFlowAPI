package com.att.tdp.issueflow;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;

class SoftDeleteIntegrationTest extends AbstractIntegrationTest {

	@Test
	void softDeletedTicketHiddenFromStandardQueries() throws Exception {
		AuthContext admin = registerAdmin();
		JsonNode project = createProject(admin.token(), admin.userId(), "Soft-" + uniqueId());
		long projectId = project.get("id").asLong();
		JsonNode ticket = createTicket(admin.token(), projectId, "Soft-" + uniqueId());
		long ticketId = ticket.get("id").asLong();

		mockMvc.perform(delete("/tickets/" + ticketId)
						.header("Authorization", "Bearer " + admin.token()))
				.andExpect(status().isOk());

		mockMvc.perform(get("/tickets/" + ticketId)
						.header("Authorization", "Bearer " + admin.token()))
				.andExpect(status().isNotFound());

		mockMvc.perform(get("/tickets").param("projectId", String.valueOf(projectId))
						.header("Authorization", "Bearer " + admin.token()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$", hasSize(0)));
	}

	@Test
	void adminCanListAndRestoreDeletedTicket() throws Exception {
		AuthContext admin = registerAdmin();
		JsonNode project = createProject(admin.token(), admin.userId(), "Restore-" + uniqueId());
		long projectId = project.get("id").asLong();
		JsonNode ticket = createTicket(admin.token(), projectId, "Restore-" + uniqueId());
		long ticketId = ticket.get("id").asLong();

		mockMvc.perform(delete("/tickets/" + ticketId)
						.header("Authorization", "Bearer " + admin.token()))
				.andExpect(status().isOk());

		mockMvc.perform(get("/tickets/deleted").param("projectId", String.valueOf(projectId))
						.header("Authorization", "Bearer " + admin.token()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].id").value(ticketId));

		mockMvc.perform(post("/tickets/" + ticketId + "/restore")
						.header("Authorization", "Bearer " + admin.token()))
				.andExpect(status().isOk());

		mockMvc.perform(get("/tickets/" + ticketId)
						.header("Authorization", "Bearer " + admin.token()))
				.andExpect(status().isOk());
	}

	@Test
	void developerCannotListDeletedTickets() throws Exception {
		AuthContext admin = registerAdmin();
		AuthContext developer = registerDeveloper();
		JsonNode project = createProject(admin.token(), admin.userId(), "DevSoft-" + uniqueId());
		long projectId = project.get("id").asLong();
		JsonNode ticket = createTicket(admin.token(), projectId, "DevSoft-" + uniqueId());

		mockMvc.perform(delete("/tickets/" + ticket.get("id").asLong())
						.header("Authorization", "Bearer " + admin.token()))
				.andExpect(status().isOk());

		mockMvc.perform(get("/tickets/deleted").param("projectId", String.valueOf(projectId))
						.header("Authorization", "Bearer " + developer.token()))
				.andExpect(status().isForbidden());
	}
}

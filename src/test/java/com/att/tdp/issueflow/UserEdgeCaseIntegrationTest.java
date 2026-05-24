package com.att.tdp.issueflow;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

class UserEdgeCaseIntegrationTest extends AbstractIntegrationTest {

	@Test
	void subsequentRegistrationForcesDeveloperRole() throws Exception {
		registerAdmin();

		JsonNode user = registerUser("devrole", "devrole@example.com", "ADMIN", "password123");
		org.junit.jupiter.api.Assertions.assertEquals("DEVELOPER", user.get("role").asText());
	}

	@Test
	void logoutIsIdempotent() throws Exception {
		AuthContext admin = registerAdmin();

		mockMvc.perform(post("/auth/logout").header("Authorization", "Bearer " + admin.token()))
				.andExpect(status().isOk());

		mockMvc.perform(post("/auth/logout").header("Authorization", "Bearer " + admin.token()))
				.andExpect(status().isOk());
	}

	@Test
	void adminCannotDeleteUserWhoOwnsProject() throws Exception {
		AuthContext admin = registerAdmin();
		AuthContext owner = registerDeveloper();
		createProject(owner.token(), owner.userId(), "Owned-" + uniqueId());

		mockMvc.perform(delete("/users/" + owner.userId())
						.header("Authorization", "Bearer " + admin.token()))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.message").value("Cannot delete user who owns a project"));
	}

	@Test
	void adminCannotDeleteUserWithOpenTicketAssignments() throws Exception {
		AuthContext admin = registerAdmin();
		AuthContext owner = registerDeveloper();
		AuthContext assignee = registerDeveloper();
		JsonNode project = createProject(owner.token(), owner.userId(), "Assign-" + uniqueId());
		long projectId = project.get("id").asLong();
		addProjectMember(owner.token(), projectId, assignee.userId());

		mockMvc.perform(post("/tickets")
						.header("Authorization", "Bearer " + owner.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "title": "Assigned-%s",
								  "description": "Open work",
								  "priority": "HIGH",
								  "type": "BUG",
								  "projectId": %d,
								  "assigneeId": %d
								}
								""".formatted(uniqueId(), projectId, assignee.userId())))
				.andExpect(status().isOk());

		mockMvc.perform(delete("/users/" + assignee.userId())
						.header("Authorization", "Bearer " + admin.token()))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.message").value("Cannot delete user with non-DONE ticket assignments"));
	}
}

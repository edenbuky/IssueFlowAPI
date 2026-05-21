package com.att.tdp.issueflow;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

class UserAdminIntegrationTest extends AbstractIntegrationTest {

	@Test
	void adminCanUpdateUser() throws Exception {
		AuthContext admin = registerAdmin();
		AuthContext developer = registerDeveloper();

		mockMvc.perform(post("/users/update/" + developer.userId())
						.header("Authorization", "Bearer " + admin.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{ "fullName": "Updated Name", "role": "ADMIN" }
								"""))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.fullName").value("Updated Name"))
				.andExpect(jsonPath("$.role").value("ADMIN"));
	}

	@Test
	void developerCannotUpdateUser() throws Exception {
		AuthContext developer = registerDeveloper();
		AuthContext target = registerDeveloper();

		mockMvc.perform(post("/users/update/" + target.userId())
						.header("Authorization", "Bearer " + developer.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{ "fullName": "Hacked" }
								"""))
				.andExpect(status().isForbidden());
	}

	@Test
	void adminCanDeleteUser() throws Exception {
		AuthContext admin = registerAdmin();
		AuthContext developer = registerDeveloper();

		mockMvc.perform(delete("/users/" + developer.userId())
						.header("Authorization", "Bearer " + admin.token()))
				.andExpect(status().isOk());
	}

	@Test
	void adminUpdateCreatesAuditLogEntry() throws Exception {
		AuthContext admin = registerAdmin();
		AuthContext developer = registerDeveloper();

		mockMvc.perform(post("/users/update/" + developer.userId())
						.header("Authorization", "Bearer " + admin.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{ "fullName": "Audited Name" }
								"""))
				.andExpect(status().isOk());

		mockMvc.perform(get("/audit-logs")
						.header("Authorization", "Bearer " + admin.token())
						.param("entityType", "USER")
						.param("entityId", String.valueOf(developer.userId()))
						.param("action", "UPDATE"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].entityType").value("USER"))
				.andExpect(jsonPath("$[0].action").value("UPDATE"))
				.andExpect(jsonPath("$[0].actor").value("USER"));
	}
}

package com.att.tdp.issueflow;

import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

class UserAndAuthIntegrationTest extends AbstractIntegrationTest {

	@Test
	void registersUserAndListsWithAuthentication() throws Exception {
		registerUser("jdoe", "jdoe@example.com", "DEVELOPER", "secret123");

		String token = login("jdoe", "secret123");

		mockMvc.perform(get("/users").header("Authorization", "Bearer " + token))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$..username", hasItem("jdoe")))
				.andExpect(jsonPath("$[0].password").doesNotExist())
				.andExpect(jsonPath("$[0].passwordHash").doesNotExist());
	}

	@Test
	void rejectsDuplicateUsername() throws Exception {
		registerUser("alice", "alice@example.com", "DEVELOPER", "secret123");

		mockMvc.perform(post("/users")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "username": "alice",
								  "email": "other@example.com",
								  "fullName": "Alice Two",
								  "role": "DEVELOPER",
								  "password": "secret123"
								}
								"""))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status").value(400))
				.andExpect(jsonPath("$.message").isString());
	}

	@Test
	void loginLogoutAndMe() throws Exception {
		AuthContext admin = registerAdmin();

		mockMvc.perform(get("/auth/me").header("Authorization", "Bearer " + admin.token()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.username").value(admin.username()))
				.andExpect(jsonPath("$.role").value("ADMIN"));

		mockMvc.perform(post("/auth/logout").header("Authorization", "Bearer " + admin.token()))
				.andExpect(status().isOk());

		mockMvc.perform(get("/auth/me").header("Authorization", "Bearer " + admin.token()))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void protectedEndpointRequiresAuthentication() throws Exception {
		mockMvc.perform(get("/users"))
				.andExpect(status().isUnauthorized());
	}
}

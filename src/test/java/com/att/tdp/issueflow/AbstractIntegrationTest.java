package com.att.tdp.issueflow;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
public abstract class AbstractIntegrationTest {

	@Autowired
	protected MockMvc mockMvc;

	@Autowired
	protected ObjectMapper objectMapper;

	protected String uniqueId() {
		return UUID.randomUUID().toString().substring(0, 8);
	}

	protected JsonNode registerUser(String username, String email, String role, String password) throws Exception {
		MvcResult result = mockMvc.perform(post("/users")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "username": "%s",
								  "email": "%s",
								  "fullName": "%s User",
								  "role": "%s",
								  "password": "%s"
								}
								""".formatted(username, email, username, role, password)))
				.andExpect(status().isOk())
				.andReturn();
		return objectMapper.readTree(result.getResponse().getContentAsString());
	}

	protected String login(String username, String password) throws Exception {
		MvcResult result = mockMvc.perform(post("/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "username": "%s",
								  "password": "%s"
								}
								""".formatted(username, password)))
				.andExpect(status().isOk())
				.andReturn();
		return objectMapper.readTree(result.getResponse().getContentAsString()).get("accessToken").asText();
	}

	protected JsonNode createProject(String token, Long ownerId, String name) throws Exception {
		MvcResult result = mockMvc.perform(post("/projects")
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "name": "%s",
								  "description": "Test project",
								  "ownerId": %d
								}
								""".formatted(name, ownerId)))
				.andExpect(status().isOk())
				.andReturn();
		return objectMapper.readTree(result.getResponse().getContentAsString());
	}

	protected JsonNode createTicket(String token, Long projectId, String title) throws Exception {
		MvcResult result = mockMvc.perform(post("/tickets")
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "title": "%s",
								  "description": "Test ticket",
								  "priority": "HIGH",
								  "type": "BUG",
								  "projectId": %d
								}
								""".formatted(title, projectId)))
				.andExpect(status().isOk())
				.andReturn();
		return objectMapper.readTree(result.getResponse().getContentAsString());
	}

	protected AuthContext registerAdmin() throws Exception {
		String suffix = uniqueId();
		String username = "admin" + suffix;
		JsonNode user = registerUser(username, username + "@example.com", "ADMIN", "password123");
		String token = login(username, "password123");
		return new AuthContext(user.get("id").asLong(), token, username);
	}

	protected AuthContext registerDeveloper() throws Exception {
		String suffix = uniqueId();
		String username = "dev" + suffix;
		JsonNode user = registerUser(username, username + "@example.com", "DEVELOPER", "password123");
		String token = login(username, "password123");
		return new AuthContext(user.get("id").asLong(), token, username);
	}

	protected record AuthContext(long userId, String token, String username) {
	}
}

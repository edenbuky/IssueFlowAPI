package com.att.tdp.issueflow;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.att.tdp.issueflow.domain.User;
import com.att.tdp.issueflow.domain.UserRole;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.att.tdp.issueflow.repository.UserRepository;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
public abstract class AbstractIntegrationTest {

	@Autowired
	protected MockMvc mockMvc;

	@Autowired
	protected ObjectMapper objectMapper;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private PasswordEncoder passwordEncoder;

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

	protected void addProjectMember(String token, long projectId, long userId) throws Exception {
		mockMvc.perform(post("/projects/" + projectId + "/members")
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{ "userId": %d }
								""".formatted(userId)))
				.andExpect(status().isOk());
	}

	protected JsonNode patchTicket(String token, long ticketId, long version, String jsonBody) throws Exception {
		MvcResult result = mockMvc.perform(patch("/tickets/" + ticketId)
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content(jsonBody))
				.andReturn();
		return objectMapper.readTree(result.getResponse().getContentAsString());
	}

	protected MockMultipartFile textAttachment(String filename, byte[] content) {
		return new MockMultipartFile("file", filename, "text/plain", content);
	}

	protected AuthContext registerAdmin() throws Exception {
		String suffix = uniqueId();
		String username = "admin" + suffix;
		User user = new User();
		user.setUsername(username);
		user.setEmail(username + "@example.com");
		user.setFullName(username + " User");
		user.setRole(UserRole.ADMIN);
		user.setPasswordHash(passwordEncoder.encode("password123"));
		userRepository.save(user);
		String token = login(username, "password123");
		return new AuthContext(user.getId(), token, username);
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

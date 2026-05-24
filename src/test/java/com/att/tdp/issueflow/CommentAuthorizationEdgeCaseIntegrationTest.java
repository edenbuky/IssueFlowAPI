package com.att.tdp.issueflow;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

class CommentAuthorizationEdgeCaseIntegrationTest extends AbstractIntegrationTest {

	@Test
	void developerAuthorIdIsIgnoredAndJwtUserIsUsed() throws Exception {
		AuthContext admin = registerAdmin();
		AuthContext developer = registerDeveloper();
		JsonNode project = createProject(admin.token(), admin.userId(), "DevAuthor-" + uniqueId());
		JsonNode ticket = createTicket(admin.token(), project.get("id").asLong(), "Comment-" + uniqueId());

		mockMvc.perform(post("/tickets/" + ticket.get("id").asLong() + "/comments")
						.header("Authorization", "Bearer " + developer.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "authorId": %d,
								  "content": "From developer"
								}
								""".formatted(admin.userId())))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.authorId").value(developer.userId()));
	}

	@Test
	void adminCanAttributeCommentToAnotherUser() throws Exception {
		AuthContext admin = registerAdmin();
		AuthContext developer = registerDeveloper();
		JsonNode project = createProject(admin.token(), admin.userId(), "AdminAuthor-" + uniqueId());
		JsonNode ticket = createTicket(admin.token(), project.get("id").asLong(), "Comment-" + uniqueId());

		mockMvc.perform(post("/tickets/" + ticket.get("id").asLong() + "/comments")
						.header("Authorization", "Bearer " + admin.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "authorId": %d,
								  "content": "Admin attributed"
								}
								""".formatted(developer.userId())))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.authorId").value(developer.userId()));
	}

	@Test
	void nonAuthorCannotUpdateOrDeleteComment() throws Exception {
		AuthContext author = registerDeveloper();
		AuthContext other = registerDeveloper();
		JsonNode project = createProject(author.token(), author.userId(), "CommentAuth-" + uniqueId());
		JsonNode ticket = createTicket(author.token(), project.get("id").asLong(), "Comment-" + uniqueId());
		long ticketId = ticket.get("id").asLong();

		JsonNode comment = createComment(author, ticketId, "Original");
		long commentId = comment.get("id").asLong();
		long version = comment.get("version").asLong();

		mockMvc.perform(patch("/tickets/" + ticketId + "/comments/" + commentId)
						.header("Authorization", "Bearer " + other.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{ "content": "Hacked", "version": %d }
								""".formatted(version)))
				.andExpect(status().isForbidden());

		mockMvc.perform(delete("/tickets/" + ticketId + "/comments/" + commentId)
						.header("Authorization", "Bearer " + other.token()))
				.andExpect(status().isForbidden());
	}

	private JsonNode createComment(AuthContext author, long ticketId, String content) throws Exception {
		var result = mockMvc.perform(post("/tickets/" + ticketId + "/comments")
						.header("Authorization", "Bearer " + author.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "authorId": %d,
								  "content": "%s"
								}
								""".formatted(author.userId(), content)))
				.andExpect(status().isOk())
				.andReturn();
		return objectMapper.readTree(result.getResponse().getContentAsString());
	}
}

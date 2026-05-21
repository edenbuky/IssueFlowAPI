package com.att.tdp.issueflow;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

class CommentIntegrationTest extends AbstractIntegrationTest {

	@Test
	void createsCommentWithMention() throws Exception {
		AuthContext admin = registerAdmin();
		AuthContext mentioned = registerDeveloper();
		JsonNode project = createProject(admin.token(), admin.userId(), "Comment-" + uniqueId());
		JsonNode ticket = createTicket(admin.token(), project.get("id").asLong(), "Comment-" + uniqueId());

		mockMvc.perform(post("/tickets/" + ticket.get("id").asLong() + "/comments")
						.header("Authorization", "Bearer " + admin.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "authorId": %d,
								  "content": "Hello @%s!"
								}
								""".formatted(admin.userId(), mentioned.username())))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content").value("Hello @" + mentioned.username() + "!"))
				.andExpect(jsonPath("$.mentionedUsers", hasSize(1)))
				.andExpect(jsonPath("$.mentionedUsers[0].username").value(mentioned.username()));
	}

	@Test
	void rejectsUnknownMention() throws Exception {
		AuthContext admin = registerAdmin();
		JsonNode project = createProject(admin.token(), admin.userId(), "Unknown-" + uniqueId());
		JsonNode ticket = createTicket(admin.token(), project.get("id").asLong(), "Unknown-" + uniqueId());

		mockMvc.perform(post("/tickets/" + ticket.get("id").asLong() + "/comments")
						.header("Authorization", "Bearer " + admin.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "authorId": %d,
								  "content": "Hello @ghostuser!"
								}
								""".formatted(admin.userId())))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.message[0]").value("@ghostuser"));
	}

	@Test
	void reEvaluatesMentionsOnUpdate() throws Exception {
		AuthContext admin = registerAdmin();
		AuthContext dev1 = registerDeveloper();
		AuthContext dev2 = registerDeveloper();
		JsonNode project = createProject(admin.token(), admin.userId(), "Update-" + uniqueId());
		JsonNode ticket = createTicket(admin.token(), project.get("id").asLong(), "Update-" + uniqueId());
		long ticketId = ticket.get("id").asLong();

		JsonNode created = createComment(admin, ticketId, "Ping @" + dev1.username());
		long commentId = created.get("id").asLong();
		long version = created.get("version").asLong();

		mockMvc.perform(patch("/tickets/" + ticketId + "/comments/" + commentId)
						.header("Authorization", "Bearer " + admin.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "content": "Now mentioning @%s",
								  "version": %d
								}
								""".formatted(dev2.username(), version)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.mentionedUsers", hasSize(1)))
				.andExpect(jsonPath("$.mentionedUsers[0].username").value(dev2.username()));
	}

	@Test
	void staleCommentVersionReturnsConflict() throws Exception {
		AuthContext admin = registerAdmin();
		JsonNode project = createProject(admin.token(), admin.userId(), "LockC-" + uniqueId());
		JsonNode ticket = createTicket(admin.token(), project.get("id").asLong(), "LockC-" + uniqueId());
		long ticketId = ticket.get("id").asLong();

		JsonNode created = createComment(admin, ticketId, "Original");
		long commentId = created.get("id").asLong();
		long staleVersion = created.get("version").asLong();

		patchComment(admin.token(), ticketId, commentId, staleVersion, "First edit");

		mockMvc.perform(patch("/tickets/" + ticketId + "/comments/" + commentId)
						.header("Authorization", "Bearer " + admin.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "content": "Second edit",
								  "version": %d
								}
								""".formatted(staleVersion)))
				.andExpect(status().isConflict());
	}

	@Test
	void listsMentionsForUserNewestFirst() throws Exception {
		AuthContext admin = registerAdmin();
		AuthContext mentioned = registerDeveloper();
		JsonNode project = createProject(admin.token(), admin.userId(), "Mentions-" + uniqueId());
		JsonNode ticket = createTicket(admin.token(), project.get("id").asLong(), "Mentions-" + uniqueId());
		long ticketId = ticket.get("id").asLong();

		createComment(admin, ticketId, "First @" + mentioned.username());
		createComment(admin, ticketId, "Second @" + mentioned.username());

		mockMvc.perform(get("/users/" + mentioned.userId() + "/mentions")
						.header("Authorization", "Bearer " + admin.token())
						.param("page", "1")
						.param("pageSize", "10"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.total").value(2))
				.andExpect(jsonPath("$.page").value(1))
				.andExpect(jsonPath("$.data", hasSize(2)))
				.andExpect(jsonPath("$.data[0].content").value("Second @" + mentioned.username()));
	}

	@Test
	void deletesComment() throws Exception {
		AuthContext admin = registerAdmin();
		JsonNode project = createProject(admin.token(), admin.userId(), "DelC-" + uniqueId());
		JsonNode ticket = createTicket(admin.token(), project.get("id").asLong(), "DelC-" + uniqueId());
		long ticketId = ticket.get("id").asLong();

		JsonNode created = createComment(admin, ticketId, "To delete");
		long commentId = created.get("id").asLong();

		mockMvc.perform(delete("/tickets/" + ticketId + "/comments/" + commentId)
						.header("Authorization", "Bearer " + admin.token()))
				.andExpect(status().isOk());

		mockMvc.perform(get("/tickets/" + ticketId + "/comments")
						.header("Authorization", "Bearer " + admin.token()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$", hasSize(0)));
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

	private void patchComment(String token, long ticketId, long commentId, long version, String content)
			throws Exception {
		mockMvc.perform(patch("/tickets/" + ticketId + "/comments/" + commentId)
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "content": "%s",
								  "version": %d
								}
								""".formatted(content, version)))
				.andExpect(status().isOk());
	}
}

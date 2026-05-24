package com.att.tdp.issueflow;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

class TicketAuthorizationEdgeCaseIntegrationTest extends AbstractIntegrationTest {

	@Test
	void storesCreatedByIdFromAuthenticatedUser() throws Exception {
		AuthContext creator = registerDeveloper();
		JsonNode project = createProject(creator.token(), creator.userId(), "Creator-" + uniqueId());
		JsonNode ticket = createTicket(creator.token(), project.get("id").asLong(), "Created-" + uniqueId());

		mockMvc.perform(get("/tickets/" + ticket.get("id").asLong())
						.header("Authorization", "Bearer " + creator.token()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.createdById").value(creator.userId()));
	}

	@Test
	void nonMemberCannotPatchTicket() throws Exception {
		AuthContext owner = registerDeveloper();
		AuthContext outsider = registerDeveloper();
		JsonNode project = createProject(owner.token(), owner.userId(), "PatchAuth-" + uniqueId());
		JsonNode ticket = createTicket(owner.token(), project.get("id").asLong(), "Patch-" + uniqueId());

		mockMvc.perform(patch("/tickets/" + ticket.get("id").asLong())
						.header("Authorization", "Bearer " + outsider.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{ "title": "Hacked", "version": %d }
								""".formatted(ticket.get("version").asLong())))
				.andExpect(status().isForbidden());
	}

	@Test
	void memberCanPatchTicket() throws Exception {
		AuthContext owner = registerDeveloper();
		AuthContext member = registerDeveloper();
		JsonNode project = createProject(owner.token(), owner.userId(), "MemberPatch-" + uniqueId());
		long projectId = project.get("id").asLong();
		addProjectMember(owner.token(), projectId, member.userId());
		JsonNode ticket = createTicket(owner.token(), projectId, "Member-" + uniqueId());

		mockMvc.perform(patch("/tickets/" + ticket.get("id").asLong())
						.header("Authorization", "Bearer " + member.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{ "title": "Updated by member", "version": %d }
								""".formatted(ticket.get("version").asLong())))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.title").value("Updated by member"));
	}

	@Test
	void assigneeCanDeleteTicket() throws Exception {
		AuthContext owner = registerDeveloper();
		AuthContext assignee = registerDeveloper();
		JsonNode project = createProject(owner.token(), owner.userId(), "DelAssignee-" + uniqueId());
		long projectId = project.get("id").asLong();
		addProjectMember(owner.token(), projectId, assignee.userId());

		MvcResultHolder ticket = createAssignedTicket(owner, projectId, assignee.userId());

		mockMvc.perform(delete("/tickets/" + ticket.id())
						.header("Authorization", "Bearer " + assignee.token()))
				.andExpect(status().isOk());
	}

	@Test
	void nonAssigneeNonOwnerCannotDeleteTicket() throws Exception {
		AuthContext owner = registerDeveloper();
		AuthContext assignee = registerDeveloper();
		AuthContext outsider = registerDeveloper();
		JsonNode project = createProject(owner.token(), owner.userId(), "DelForbidden-" + uniqueId());
		long projectId = project.get("id").asLong();
		addProjectMember(owner.token(), projectId, assignee.userId());

		MvcResultHolder ticket = createAssignedTicket(owner, projectId, assignee.userId());

		mockMvc.perform(delete("/tickets/" + ticket.id())
						.header("Authorization", "Bearer " + outsider.token()))
				.andExpect(status().isForbidden());
	}

	@Test
	void rejectsInvalidAssigneeOnCreate() throws Exception {
		AuthContext owner = registerDeveloper();
		JsonNode project = createProject(owner.token(), owner.userId(), "Assignee-" + uniqueId());

		mockMvc.perform(post("/tickets")
						.header("Authorization", "Bearer " + owner.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "title": "Bad assignee",
								  "description": "Test",
								  "priority": "HIGH",
								  "type": "BUG",
								  "projectId": %d,
								  "assigneeId": 999999
								}
								""".formatted(project.get("id").asLong())))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.message").value("Assignee user not found: 999999"));
	}

	@Test
	void rejectsNonMemberAssigneeOnPatch() throws Exception {
		AuthContext owner = registerDeveloper();
		AuthContext nonMember = registerDeveloper();
		JsonNode project = createProject(owner.token(), owner.userId(), "PatchAssignee-" + uniqueId());
		JsonNode ticket = createTicket(owner.token(), project.get("id").asLong(), "Assign-" + uniqueId());

		mockMvc.perform(patch("/tickets/" + ticket.get("id").asLong())
						.header("Authorization", "Bearer " + owner.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "assigneeId": %d,
								  "version": %d
								}
								""".formatted(nonMember.userId(), ticket.get("version").asLong())))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.message").value("Assignee is not a project member"));
	}

	@Test
	void omittingAssigneeLeavesAssigneeUnchanged() throws Exception {
		AuthContext owner = registerDeveloper();
		AuthContext assignee = registerDeveloper();
		JsonNode project = createProject(owner.token(), owner.userId(), "Unassign-" + uniqueId());
		long projectId = project.get("id").asLong();
		addProjectMember(owner.token(), projectId, assignee.userId());

		MvcResultHolder ticket = createAssignedTicket(owner, projectId, assignee.userId());

		mockMvc.perform(patch("/tickets/" + ticket.id())
						.header("Authorization", "Bearer " + owner.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "title": "Updated title",
								  "version": %d
								}
								""".formatted(ticket.version())))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.assigneeId").value(assignee.userId()));
	}

	@Test
	void canCreateTicketWithNonTodoStatus() throws Exception {
		AuthContext owner = registerDeveloper();
		JsonNode project = createProject(owner.token(), owner.userId(), "Status-" + uniqueId());

		mockMvc.perform(post("/tickets")
						.header("Authorization", "Bearer " + owner.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "title": "InReview-%s",
								  "description": "Created in review",
								  "status": "IN_REVIEW",
								  "priority": "HIGH",
								  "type": "BUG",
								  "projectId": %d
								}
								""".formatted(uniqueId(), project.get("id").asLong())))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("IN_REVIEW"));
	}

	@Test
	void restoreRejectedWhenDuplicateActiveTicketExists() throws Exception {
		AuthContext admin = registerAdmin();
		JsonNode project = createProject(admin.token(), admin.userId(), "RestoreDup-" + uniqueId());
		long projectId = project.get("id").asLong();
		String title = "DupTitle-" + uniqueId();
		String description = "DupDesc";

		JsonNode first = createTicketWithTitleDescription(admin.token(), projectId, title, description);
		long firstId = first.get("id").asLong();

		mockMvc.perform(delete("/tickets/" + firstId)
						.header("Authorization", "Bearer " + admin.token()))
				.andExpect(status().isOk());

		createTicketWithTitleDescription(admin.token(), projectId, title, description);

		mockMvc.perform(post("/tickets/" + firstId + "/restore")
						.header("Authorization", "Bearer " + admin.token()))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.message")
						.value("A ticket with the same title and description already exists in this project"));
	}

	@Test
	void softDeletedProjectHidesTickets() throws Exception {
		AuthContext owner = registerDeveloper();
		JsonNode project = createProject(owner.token(), owner.userId(), "ProjSoft-" + uniqueId());
		long projectId = project.get("id").asLong();
		JsonNode ticket = createTicket(owner.token(), projectId, "Hidden-" + uniqueId());

		mockMvc.perform(delete("/projects/" + projectId)
						.header("Authorization", "Bearer " + owner.token()))
				.andExpect(status().isOk());

		mockMvc.perform(get("/tickets/" + ticket.get("id").asLong())
						.header("Authorization", "Bearer " + owner.token()))
				.andExpect(status().isNotFound());
	}

	private MvcResultHolder createAssignedTicket(AuthContext owner, long projectId, long assigneeId) throws Exception {
		var result = mockMvc.perform(post("/tickets")
						.header("Authorization", "Bearer " + owner.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "title": "Assigned-%s",
								  "description": "Assigned ticket",
								  "priority": "HIGH",
								  "type": "BUG",
								  "projectId": %d,
								  "assigneeId": %d
								}
								""".formatted(uniqueId(), projectId, assigneeId)))
				.andExpect(status().isOk())
				.andReturn();
		JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
		return new MvcResultHolder(body.get("id").asLong(), body.get("version").asLong());
	}

	private JsonNode createTicketWithTitleDescription(String token, long projectId, String title, String description)
			throws Exception {
		var result = mockMvc.perform(post("/tickets")
						.header("Authorization", "Bearer " + token)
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
				.andExpect(status().isOk())
				.andReturn();
		return objectMapper.readTree(result.getResponse().getContentAsString());
	}

	private record MvcResultHolder(long id, long version) {
	}
}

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

class ProjectAuthorizationEdgeCaseIntegrationTest extends AbstractIntegrationTest {

	@Test
	void developerCannotCreateProjectOwnedByAnotherUser() throws Exception {
		AuthContext admin = registerAdmin();
		AuthContext developer = registerDeveloper();

		mockMvc.perform(post("/projects")
						.header("Authorization", "Bearer " + developer.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "name": "Forbidden",
								  "description": "Not allowed",
								  "ownerId": %d
								}
								""".formatted(admin.userId())))
				.andExpect(status().isForbidden());
	}

	@Test
	void adminCanCreateProjectForAnotherUser() throws Exception {
		AuthContext admin = registerAdmin();
		AuthContext developer = registerDeveloper();

		mockMvc.perform(post("/projects")
						.header("Authorization", "Bearer " + admin.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "name": "AdminCreated",
								  "description": "For dev",
								  "ownerId": %d
								}
								""".formatted(developer.userId())))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.ownerId").value(developer.userId()));
	}

	@Test
	void developerSeesOnlyProjectsTheyBelongTo() throws Exception {
		AuthContext admin = registerAdmin();
		AuthContext member = registerDeveloper();
		AuthContext outsider = registerDeveloper();
		JsonNode project = createProject(admin.token(), admin.userId(), "Visible-" + uniqueId());
		addProjectMember(admin.token(), project.get("id").asLong(), member.userId());

		mockMvc.perform(get("/projects").header("Authorization", "Bearer " + member.token()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$", hasSize(1)))
				.andExpect(jsonPath("$[0].id").value(project.get("id").asLong()));

		mockMvc.perform(get("/projects").header("Authorization", "Bearer " + outsider.token()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$", hasSize(0)));
	}

	@Test
	void developerGets404ForNonMemberProject() throws Exception {
		AuthContext admin = registerAdmin();
		AuthContext outsider = registerDeveloper();
		JsonNode project = createProject(admin.token(), admin.userId(), "Hidden-" + uniqueId());

		mockMvc.perform(get("/projects/" + project.get("id").asLong())
						.header("Authorization", "Bearer " + outsider.token()))
				.andExpect(status().isNotFound());
	}

	@Test
	void nonOwnerDeveloperCannotPatchOrDeleteProject() throws Exception {
		AuthContext admin = registerAdmin();
		AuthContext member = registerDeveloper();
		JsonNode project = createProject(admin.token(), admin.userId(), "Patch-" + uniqueId());
		long projectId = project.get("id").asLong();
		addProjectMember(admin.token(), projectId, member.userId());

		mockMvc.perform(patch("/projects/" + projectId)
						.header("Authorization", "Bearer " + member.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{ "name": "Hacked" }
								"""))
				.andExpect(status().isForbidden());

		mockMvc.perform(delete("/projects/" + projectId)
						.header("Authorization", "Bearer " + member.token()))
				.andExpect(status().isForbidden());
	}

	@Test
	void ownerCanManageMembers() throws Exception {
		AuthContext owner = registerDeveloper();
		AuthContext member = registerDeveloper();
		JsonNode project = createProject(owner.token(), owner.userId(), "Members-" + uniqueId());
		long projectId = project.get("id").asLong();

		addProjectMember(owner.token(), projectId, member.userId());

		mockMvc.perform(delete("/projects/" + projectId + "/members/" + member.userId())
						.header("Authorization", "Bearer " + owner.token()))
				.andExpect(status().isOk());
	}

	@Test
	void cannotRemoveOwnerUntilOwnershipTransferred() throws Exception {
		AuthContext owner = registerDeveloper();
		AuthContext successor = registerDeveloper();
		JsonNode project = createProject(owner.token(), owner.userId(), "Transfer-" + uniqueId());
		long projectId = project.get("id").asLong();
		addProjectMember(owner.token(), projectId, successor.userId());

		mockMvc.perform(delete("/projects/" + projectId + "/members/" + owner.userId())
						.header("Authorization", "Bearer " + owner.token()))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.message").value("Cannot remove project owner; transfer ownership first"));

		mockMvc.perform(patch("/projects/" + projectId)
						.header("Authorization", "Bearer " + owner.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{ "ownerId": %d }
								""".formatted(successor.userId())))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.ownerId").value(successor.userId()));

		mockMvc.perform(delete("/projects/" + projectId + "/members/" + owner.userId())
						.header("Authorization", "Bearer " + successor.token()))
				.andExpect(status().isOk());
	}
}

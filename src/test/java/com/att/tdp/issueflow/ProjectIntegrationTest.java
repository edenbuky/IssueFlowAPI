package com.att.tdp.issueflow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.att.tdp.issueflow.repository.ProjectMemberRepository;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

class ProjectIntegrationTest extends AbstractIntegrationTest {

	@Autowired
	private ProjectMemberRepository projectMemberRepository;

	@Test
	void createsAndListsProject() throws Exception {
		AuthContext admin = registerAdmin();
		JsonNode project = createProject(admin.token(), admin.userId(), "Proj-" + uniqueId());

		mockMvc.perform(get("/projects/" + project.get("id").asLong())
						.header("Authorization", "Bearer " + admin.token()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.name").value(project.get("name").asText()));
	}

	@Test
	void ownerIsAddedAsProjectMember() throws Exception {
		AuthContext admin = registerAdmin();
		JsonNode project = createProject(admin.token(), admin.userId(), "Member-" + uniqueId());
		long projectId = project.get("id").asLong();

		assertThat(projectMemberRepository.existsByProjectIdAndUserId(projectId, admin.userId())).isTrue();
	}

	@Test
	void updatesProject() throws Exception {
		AuthContext admin = registerAdmin();
		JsonNode project = createProject(admin.token(), admin.userId(), "Old-" + uniqueId());

		mockMvc.perform(patch("/projects/" + project.get("id").asLong())
						.header("Authorization", "Bearer " + admin.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{ "name": "Updated Project", "description": "New desc" }
								"""))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.name").value("Updated Project"));
	}
}

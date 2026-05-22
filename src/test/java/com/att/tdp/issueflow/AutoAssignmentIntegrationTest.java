package com.att.tdp.issueflow;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.att.tdp.issueflow.domain.ProjectMember;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import com.att.tdp.issueflow.repository.ProjectMemberRepository;

class AutoAssignmentIntegrationTest extends AbstractIntegrationTest {

	@Autowired
	private ProjectMemberRepository projectMemberRepository;

	@Test
	void autoAssignsToLeastLoadedDeveloper() throws Exception {
		AuthContext admin = registerAdmin();
		AuthContext dev1 = registerDeveloper();
		AuthContext dev2 = registerDeveloper();
		JsonNode project = createProject(admin.token(), admin.userId(), "Assign-" + uniqueId());
		long projectId = project.get("id").asLong();

		addProjectMember(projectId, dev1.userId());
		addProjectMember(projectId, dev2.userId());

		createTicketWithAssignee(admin.token(), projectId, "T1-" + uniqueId(), dev1.userId());
		createTicketWithAssignee(admin.token(), projectId, "T2-" + uniqueId(), dev1.userId());

		JsonNode ticket = createTicketWithoutAssignee(admin.token(), projectId, "New-" + uniqueId());

		mockMvc.perform(get("/tickets/" + ticket.get("id").asLong())
						.header("Authorization", "Bearer " + admin.token()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.assigneeId").value(dev2.userId()));
	}

	@Test
	void tieBreaksByRegistrationOrder() throws Exception {
		AuthContext admin = registerAdmin();
		AuthContext dev1 = registerDeveloper();
		AuthContext dev2 = registerDeveloper();
		JsonNode project = createProject(admin.token(), admin.userId(), "Tie-" + uniqueId());
		long projectId = project.get("id").asLong();

		addProjectMember(projectId, dev1.userId());
		addProjectMember(projectId, dev2.userId());

		JsonNode ticket = createTicketWithoutAssignee(admin.token(), projectId, "TieTicket-" + uniqueId());

		long expectedAssignee = dev1.userId() < dev2.userId() ? dev1.userId() : dev2.userId();
		mockMvc.perform(get("/tickets/" + ticket.get("id").asLong())
						.header("Authorization", "Bearer " + admin.token()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.assigneeId").value(expectedAssignee));
	}

	@Test
	void noDeveloperMembersLeavesAssigneeNull() throws Exception {
		AuthContext admin = registerAdmin();
		JsonNode project = createProject(admin.token(), admin.userId(), "NoDev-" + uniqueId());

		JsonNode ticket = createTicketWithoutAssignee(admin.token(), project.get("id").asLong(), "Unassigned-" + uniqueId());

		mockMvc.perform(get("/tickets/" + ticket.get("id").asLong())
						.header("Authorization", "Bearer " + admin.token()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.assigneeId").doesNotExist());
	}

	@Test
	void workloadEndpointReturnsSortedOpenTicketCounts() throws Exception {
		AuthContext admin = registerAdmin();
		AuthContext dev1 = registerDeveloper();
		AuthContext dev2 = registerDeveloper();
		JsonNode project = createProject(admin.token(), admin.userId(), "Load-" + uniqueId());
		long projectId = project.get("id").asLong();

		addProjectMember(projectId, dev1.userId());
		addProjectMember(projectId, dev2.userId());

		createTicketWithAssignee(admin.token(), projectId, "W1-" + uniqueId(), dev1.userId());
		createTicketWithAssignee(admin.token(), projectId, "W2-" + uniqueId(), dev1.userId());
		createTicketWithAssignee(admin.token(), projectId, "W3-" + uniqueId(), dev2.userId());

		mockMvc.perform(get("/projects/" + projectId + "/workload")
						.header("Authorization", "Bearer " + admin.token()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$", hasSize(2)))
				.andExpect(jsonPath("$[0].openTicketCount").value(1))
				.andExpect(jsonPath("$[1].openTicketCount").value(2));
	}

	@Test
	void autoAssignCreatesAuditEntry() throws Exception {
		AuthContext admin = registerAdmin();
		AuthContext dev = registerDeveloper();
		JsonNode project = createProject(admin.token(), admin.userId(), "AuditAssign-" + uniqueId());
		long projectId = project.get("id").asLong();
		addProjectMember(projectId, dev.userId());

		JsonNode ticket = createTicketWithoutAssignee(admin.token(), projectId, "Audit-" + uniqueId());
		long ticketId = ticket.get("id").asLong();

		mockMvc.perform(get("/audit-logs")
						.header("Authorization", "Bearer " + admin.token())
						.param("entityType", "TICKET")
						.param("entityId", String.valueOf(ticketId))
						.param("action", "AUTO_ASSIGN"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].action").value("AUTO_ASSIGN"))
				.andExpect(jsonPath("$[0].actor").value("SYSTEM"));
	}

	private void addProjectMember(long projectId, long userId) {
		projectMemberRepository.save(new ProjectMember(projectId, userId));
	}

	private JsonNode createTicketWithoutAssignee(String token, long projectId, String title) throws Exception {
		MvcResult result = mockMvc.perform(post("/tickets")
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "title": "%s",
								  "description": "Auto assign test",
								  "priority": "HIGH",
								  "type": "BUG",
								  "projectId": %d
								}
								""".formatted(title, projectId)))
				.andExpect(status().isOk())
				.andReturn();
		return objectMapper.readTree(result.getResponse().getContentAsString());
	}

	private JsonNode createTicketWithAssignee(String token, long projectId, String title, long assigneeId)
			throws Exception {
		MvcResult result = mockMvc.perform(post("/tickets")
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "title": "%s",
								  "description": "Assigned ticket",
								  "priority": "HIGH",
								  "type": "BUG",
								  "projectId": %d,
								  "assigneeId": %d
								}
								""".formatted(title, projectId, assigneeId)))
				.andExpect(status().isOk())
				.andReturn();
		return objectMapper.readTree(result.getResponse().getContentAsString());
	}
}

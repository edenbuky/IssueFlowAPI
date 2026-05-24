package com.att.tdp.issueflow;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;

class AuditLogIntegrationTest extends AbstractIntegrationTest {

	@Test
	void adminCanFilterAuditLogs() throws Exception {
		AuthContext admin = registerAdmin();
		AuthContext developer = registerDeveloper();

		mockMvc.perform(get("/audit-logs")
						.header("Authorization", "Bearer " + admin.token())
						.param("entityType", "USER")
						.param("action", "CREATE"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].entityType").value("USER"))
				.andExpect(jsonPath("$[0].action").value("CREATE"));
	}

	@Test
	void developerSeesScopedAuditLogs() throws Exception {
		AuthContext developer = registerDeveloper();

		mockMvc.perform(get("/audit-logs")
						.header("Authorization", "Bearer " + developer.token()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$").isArray());
	}

	@Test
	void developerSeesProjectLogsButNotUserLogs() throws Exception {
		AuthContext admin = registerAdmin();
		AuthContext developer = registerDeveloper();
		JsonNode project = createProject(admin.token(), admin.userId(), "AuditScope-" + uniqueId());
		long projectId = project.get("id").asLong();
		addProjectMember(admin.token(), projectId, developer.userId());
		createTicket(admin.token(), projectId, "AuditTicket-" + uniqueId());

		mockMvc.perform(get("/audit-logs")
						.header("Authorization", "Bearer " + developer.token())
						.param("entityType", "PROJECT")
						.param("entityId", String.valueOf(projectId)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].entityType").value("PROJECT"));

		mockMvc.perform(get("/audit-logs")
						.header("Authorization", "Bearer " + developer.token())
						.param("entityType", "USER")
						.param("action", "CREATE"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$").isEmpty());
	}
}

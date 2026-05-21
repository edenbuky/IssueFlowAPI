package com.att.tdp.issueflow;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
	void developerCannotAccessAuditLogs() throws Exception {
		AuthContext developer = registerDeveloper();

		mockMvc.perform(get("/audit-logs")
						.header("Authorization", "Bearer " + developer.token()))
				.andExpect(status().isForbidden());
	}
}

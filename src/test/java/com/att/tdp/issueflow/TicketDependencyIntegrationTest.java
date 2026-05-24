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

class TicketDependencyIntegrationTest extends AbstractIntegrationTest {

	@Test
	void canAddDependencyAndListBlockers() throws Exception {
		AuthContext admin = registerAdmin();
		JsonNode project = createProject(admin.token(), admin.userId(), "Dep-" + uniqueId());
		long projectId = project.get("id").asLong();
		JsonNode blocked = createTicket(admin.token(), projectId, "Blocked-" + uniqueId());
		JsonNode blocker = createTicket(admin.token(), projectId, "Blocker-" + uniqueId());
		long blockedId = blocked.get("id").asLong();
		long blockerId = blocker.get("id").asLong();

		mockMvc.perform(post("/tickets/" + blockedId + "/dependencies")
						.header("Authorization", "Bearer " + admin.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{ "blockedBy": %d }
								""".formatted(blockerId)))
				.andExpect(status().isOk());

		mockMvc.perform(get("/tickets/" + blockedId + "/dependencies")
						.header("Authorization", "Bearer " + admin.token()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].id").value(blockerId))
				.andExpect(jsonPath("$[0].title").value(blocker.get("title").asText()))
				.andExpect(jsonPath("$[0].status").value("TODO"));
	}

	@Test
	void unresolvedBlockerPreventsDoneTransition() throws Exception {
		AuthContext admin = registerAdmin();
		JsonNode project = createProject(admin.token(), admin.userId(), "Block-" + uniqueId());
		long projectId = project.get("id").asLong();
		JsonNode blocked = createTicket(admin.token(), projectId, "Blocked-" + uniqueId());
		JsonNode blocker = createTicket(admin.token(), projectId, "Blocker-" + uniqueId());
		long blockedId = blocked.get("id").asLong();
		long blockerId = blocker.get("id").asLong();

		mockMvc.perform(post("/tickets/" + blockedId + "/dependencies")
						.header("Authorization", "Bearer " + admin.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{ "blockedBy": %d }
								""".formatted(blockerId)))
				.andExpect(status().isOk());

		long version = blocked.get("version").asLong();
		version = patchStatus(admin.token(), blockedId, version, "IN_PROGRESS").get("version").asLong();
		version = patchStatus(admin.token(), blockedId, version, "IN_REVIEW").get("version").asLong();

		mockMvc.perform(patch("/tickets/" + blockedId)
						.header("Authorization", "Bearer " + admin.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{ "status": "DONE", "version": %d }
								""".formatted(version)))
				.andExpect(status().isBadRequest());
	}

	@Test
	void rejectsCrossProjectDependency() throws Exception {
		AuthContext admin = registerAdmin();
		JsonNode projectA = createProject(admin.token(), admin.userId(), "ProjA-" + uniqueId());
		JsonNode projectB = createProject(admin.token(), admin.userId(), "ProjB-" + uniqueId());
		JsonNode blocked = createTicket(admin.token(), projectA.get("id").asLong(), "Blocked-" + uniqueId());
		JsonNode blocker = createTicket(admin.token(), projectB.get("id").asLong(), "Blocker-" + uniqueId());

		mockMvc.perform(post("/tickets/" + blocked.get("id").asLong() + "/dependencies")
						.header("Authorization", "Bearer " + admin.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{ "blockedBy": %d }
								""".formatted(blocker.get("id").asLong())))
				.andExpect(status().isBadRequest());
	}

	@Test
	void softDeletedBlockerStillBlocksDoneTransition() throws Exception {
		AuthContext admin = registerAdmin();
		JsonNode project = createProject(admin.token(), admin.userId(), "Soft-" + uniqueId());
		long projectId = project.get("id").asLong();
		JsonNode blocked = createTicket(admin.token(), projectId, "Blocked-" + uniqueId());
		JsonNode blocker = createTicket(admin.token(), projectId, "Blocker-" + uniqueId());
		long blockedId = blocked.get("id").asLong();
		long blockerId = blocker.get("id").asLong();

		mockMvc.perform(post("/tickets/" + blockedId + "/dependencies")
						.header("Authorization", "Bearer " + admin.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{ "blockedBy": %d }
								""".formatted(blockerId)))
				.andExpect(status().isOk());

		mockMvc.perform(delete("/tickets/" + blockerId)
						.header("Authorization", "Bearer " + admin.token()))
				.andExpect(status().isOk());

		long version = blocked.get("version").asLong();
		version = patchStatus(admin.token(), blockedId, version, "IN_PROGRESS").get("version").asLong();
		version = patchStatus(admin.token(), blockedId, version, "IN_REVIEW").get("version").asLong();

		mockMvc.perform(patch("/tickets/" + blockedId)
						.header("Authorization", "Bearer " + admin.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{ "status": "DONE", "version": %d }
								""".formatted(version)))
				.andExpect(status().isBadRequest());
	}

	@Test
	void removingDependencyAllowsDoneTransition() throws Exception {
		AuthContext admin = registerAdmin();
		JsonNode project = createProject(admin.token(), admin.userId(), "Remove-" + uniqueId());
		long projectId = project.get("id").asLong();
		JsonNode blocked = createTicket(admin.token(), projectId, "Blocked-" + uniqueId());
		JsonNode blocker = createTicket(admin.token(), projectId, "Blocker-" + uniqueId());
		long blockedId = blocked.get("id").asLong();
		long blockerId = blocker.get("id").asLong();

		mockMvc.perform(post("/tickets/" + blockedId + "/dependencies")
						.header("Authorization", "Bearer " + admin.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{ "blockedBy": %d }
								""".formatted(blockerId)))
				.andExpect(status().isOk());

		mockMvc.perform(delete("/tickets/" + blockedId + "/dependencies/" + blockerId)
						.header("Authorization", "Bearer " + admin.token()))
				.andExpect(status().isOk());

		long version = blocked.get("version").asLong();
		version = patchStatus(admin.token(), blockedId, version, "IN_PROGRESS").get("version").asLong();
		version = patchStatus(admin.token(), blockedId, version, "IN_REVIEW").get("version").asLong();

		mockMvc.perform(patch("/tickets/" + blockedId)
						.header("Authorization", "Bearer " + admin.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{ "status": "DONE", "version": %d }
								""".formatted(version)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("DONE"));
	}

	@Test
	void completingBlockerAllowsDoneTransition() throws Exception {
		AuthContext admin = registerAdmin();
		JsonNode project = createProject(admin.token(), admin.userId(), "Complete-" + uniqueId());
		long projectId = project.get("id").asLong();
		JsonNode blocked = createTicket(admin.token(), projectId, "Blocked-" + uniqueId());
		JsonNode blocker = createTicket(admin.token(), projectId, "Blocker-" + uniqueId());
		long blockedId = blocked.get("id").asLong();
		long blockerId = blocker.get("id").asLong();

		mockMvc.perform(post("/tickets/" + blockedId + "/dependencies")
						.header("Authorization", "Bearer " + admin.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{ "blockedBy": %d }
								""".formatted(blockerId)))
				.andExpect(status().isOk());

		long blockerVersion = blocker.get("version").asLong();
		blockerVersion = patchStatus(admin.token(), blockerId, blockerVersion, "IN_PROGRESS").get("version").asLong();
		blockerVersion = patchStatus(admin.token(), blockerId, blockerVersion, "IN_REVIEW").get("version").asLong();
		patchStatus(admin.token(), blockerId, blockerVersion, "DONE");

		long version = blocked.get("version").asLong();
		version = patchStatus(admin.token(), blockedId, version, "IN_PROGRESS").get("version").asLong();
		version = patchStatus(admin.token(), blockedId, version, "IN_REVIEW").get("version").asLong();

		mockMvc.perform(patch("/tickets/" + blockedId)
						.header("Authorization", "Bearer " + admin.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{ "status": "DONE", "version": %d }
								""".formatted(version)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("DONE"));
	}

	@Test
	void rejectsSelfDependency() throws Exception {
		AuthContext admin = registerAdmin();
		JsonNode project = createProject(admin.token(), admin.userId(), "Self-" + uniqueId());
		JsonNode ticket = createTicket(admin.token(), project.get("id").asLong(), "Self-" + uniqueId());
		long ticketId = ticket.get("id").asLong();

		mockMvc.perform(post("/tickets/" + ticketId + "/dependencies")
						.header("Authorization", "Bearer " + admin.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{ "blockedBy": %d }
								""".formatted(ticketId)))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.message").value("A ticket cannot block itself"));
	}

	@Test
	void rejectsCircularDependency() throws Exception {
		AuthContext admin = registerAdmin();
		JsonNode project = createProject(admin.token(), admin.userId(), "Cycle-" + uniqueId());
		long projectId = project.get("id").asLong();
		JsonNode ticketA = createTicket(admin.token(), projectId, "A-" + uniqueId());
		JsonNode ticketB = createTicket(admin.token(), projectId, "B-" + uniqueId());
		long aId = ticketA.get("id").asLong();
		long bId = ticketB.get("id").asLong();

		mockMvc.perform(post("/tickets/" + aId + "/dependencies")
						.header("Authorization", "Bearer " + admin.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{ "blockedBy": %d }
								""".formatted(bId)))
				.andExpect(status().isOk());

		mockMvc.perform(post("/tickets/" + bId + "/dependencies")
						.header("Authorization", "Bearer " + admin.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{ "blockedBy": %d }
								""".formatted(aId)))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.message").value("Circular dependency detected"));
	}

	@Test
	void rejectsDuplicateDependency() throws Exception {
		AuthContext admin = registerAdmin();
		JsonNode project = createProject(admin.token(), admin.userId(), "Dup-" + uniqueId());
		long projectId = project.get("id").asLong();
		JsonNode blocked = createTicket(admin.token(), projectId, "Blocked-" + uniqueId());
		JsonNode blocker = createTicket(admin.token(), projectId, "Blocker-" + uniqueId());
		long blockedId = blocked.get("id").asLong();
		long blockerId = blocker.get("id").asLong();

		mockMvc.perform(post("/tickets/" + blockedId + "/dependencies")
						.header("Authorization", "Bearer " + admin.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{ "blockedBy": %d }
								""".formatted(blockerId)))
				.andExpect(status().isOk());

		mockMvc.perform(post("/tickets/" + blockedId + "/dependencies")
						.header("Authorization", "Bearer " + admin.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{ "blockedBy": %d }
								""".formatted(blockerId)))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.message")
						.value("Ticket " + blockedId + " is already blocked by ticket " + blockerId));
	}

	@Test
	void dependencyCreateAndDeleteAreAudited() throws Exception {
		AuthContext admin = registerAdmin();
		JsonNode project = createProject(admin.token(), admin.userId(), "Audit-" + uniqueId());
		long projectId = project.get("id").asLong();
		JsonNode blocked = createTicket(admin.token(), projectId, "Blocked-" + uniqueId());
		JsonNode blocker = createTicket(admin.token(), projectId, "Blocker-" + uniqueId());
		long blockedId = blocked.get("id").asLong();
		long blockerId = blocker.get("id").asLong();

		mockMvc.perform(post("/tickets/" + blockedId + "/dependencies")
						.header("Authorization", "Bearer " + admin.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{ "blockedBy": %d }
								""".formatted(blockerId)))
				.andExpect(status().isOk());

		mockMvc.perform(get("/audit-logs")
						.header("Authorization", "Bearer " + admin.token())
						.param("entityType", "TICKET_DEPENDENCY")
						.param("action", "CREATE"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].entityType").value("TICKET_DEPENDENCY"))
				.andExpect(jsonPath("$[0].action").value("CREATE"));

		mockMvc.perform(delete("/tickets/" + blockedId + "/dependencies/" + blockerId)
						.header("Authorization", "Bearer " + admin.token()))
				.andExpect(status().isOk());

		mockMvc.perform(get("/audit-logs")
						.header("Authorization", "Bearer " + admin.token())
						.param("entityType", "TICKET_DEPENDENCY")
						.param("action", "DELETE"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].entityType").value("TICKET_DEPENDENCY"))
				.andExpect(jsonPath("$[0].action").value("DELETE"));
	}

	private JsonNode patchStatus(String token, long ticketId, long version, String status) throws Exception {
		var result = mockMvc.perform(patch("/tickets/" + ticketId)
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{ "status": "%s", "version": %d }
								""".formatted(status, version)))
				.andExpect(status().isOk())
				.andReturn();
		return objectMapper.readTree(result.getResponse().getContentAsString());
	}
}

package com.att.tdp.issueflow;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.att.tdp.issueflow.domain.TicketPriority;
import com.att.tdp.issueflow.repository.TicketRepository;
import com.att.tdp.issueflow.scheduler.EscalationScheduler;
import com.fasterxml.jackson.databind.JsonNode;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

class EscalationSchedulerIntegrationTest extends AbstractIntegrationTest {

	@Autowired
	private EscalationScheduler escalationScheduler;

	@Autowired
	private TicketRepository ticketRepository;

	@Test
	void promotesOverdueTicketOnePriorityLevel() throws Exception {
		AuthContext admin = registerAdmin();
		JsonNode project = createProject(admin.token(), admin.userId(), "Esc-" + uniqueId());
		JsonNode ticket = createOverdueTicket(admin.token(), project.get("id").asLong(), "LOW");
		long ticketId = ticket.get("id").asLong();

		escalationScheduler.escalateOverdueTickets();

		mockMvc.perform(get("/tickets/" + ticketId)
						.header("Authorization", "Bearer " + admin.token()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.priority").value("MEDIUM"))
				.andExpect(jsonPath("$.isOverdue").value(false));
	}

	@Test
	void escalationChainReachesCriticalAndSetsOverdue() throws Exception {
		AuthContext admin = registerAdmin();
		JsonNode project = createProject(admin.token(), admin.userId(), "Chain-" + uniqueId());
		long projectId = project.get("id").asLong();
		JsonNode ticket = createOverdueTicket(admin.token(), projectId, "LOW");
		long ticketId = ticket.get("id").asLong();

		escalationScheduler.escalateOverdueTickets();
		escalationScheduler.escalateOverdueTickets();
		escalationScheduler.escalateOverdueTickets();
		escalationScheduler.escalateOverdueTickets();

		mockMvc.perform(get("/tickets/" + ticketId)
						.header("Authorization", "Bearer " + admin.token()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.priority").value("CRITICAL"))
				.andExpect(jsonPath("$.isOverdue").value(true));
	}

	@Test
	void criticalOverdueEscalationIsIdempotent() throws Exception {
		AuthContext admin = registerAdmin();
		JsonNode project = createProject(admin.token(), admin.userId(), "Crit-" + uniqueId());
		JsonNode ticket = createOverdueTicket(admin.token(), project.get("id").asLong(), "CRITICAL");
		long ticketId = ticket.get("id").asLong();

		escalationScheduler.escalateOverdueTickets();
		escalationScheduler.escalateOverdueTickets();

		mockMvc.perform(get("/tickets/" + ticketId)
						.header("Authorization", "Bearer " + admin.token()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.priority").value("CRITICAL"))
				.andExpect(jsonPath("$.isOverdue").value(true));
	}

	@Test
	void manualPriorityPatchClearsOverdueFlag() throws Exception {
		AuthContext admin = registerAdmin();
		JsonNode project = createProject(admin.token(), admin.userId(), "Reset-" + uniqueId());
		JsonNode ticket = createOverdueTicket(admin.token(), project.get("id").asLong(), "CRITICAL");
		long ticketId = ticket.get("id").asLong();

		escalationScheduler.escalateOverdueTickets();

		long version = objectMapper.readTree(mockMvc.perform(get("/tickets/" + ticketId)
						.header("Authorization", "Bearer " + admin.token()))
				.andReturn().getResponse().getContentAsString()).get("version").asLong();

		mockMvc.perform(patch("/tickets/" + ticketId)
						.header("Authorization", "Bearer " + admin.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{ "priority": "HIGH", "version": %d }
								""".formatted(version)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.isOverdue").value(false));
	}

	@Test
	void skipsSoftDeletedTicket() throws Exception {
		AuthContext admin = registerAdmin();
		JsonNode project = createProject(admin.token(), admin.userId(), "EscSoft-" + uniqueId());
		JsonNode ticket = createOverdueTicket(admin.token(), project.get("id").asLong(), "LOW");
		long ticketId = ticket.get("id").asLong();

		mockMvc.perform(delete("/tickets/" + ticketId)
						.header("Authorization", "Bearer " + admin.token()))
				.andExpect(status().isOk());

		escalationScheduler.escalateOverdueTickets();

		mockMvc.perform(get("/tickets/deleted").param("projectId", String.valueOf(project.get("id").asLong()))
						.header("Authorization", "Bearer " + admin.token()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].priority").value("LOW"));
	}

	@Test
	void skipsTicketInSoftDeletedProject() throws Exception {
		AuthContext admin = registerAdmin();
		JsonNode project = createProject(admin.token(), admin.userId(), "EscProjSoft-" + uniqueId());
		long projectId = project.get("id").asLong();
		JsonNode ticket = createOverdueTicket(admin.token(), projectId, "LOW");
		long ticketId = ticket.get("id").asLong();

		mockMvc.perform(delete("/projects/" + projectId)
						.header("Authorization", "Bearer " + admin.token()))
				.andExpect(status().isOk());

		escalationScheduler.escalateOverdueTickets();

		var ticketEntity = ticketRepository.findById(ticketId).orElseThrow();
		org.junit.jupiter.api.Assertions.assertEquals(TicketPriority.LOW, ticketEntity.getPriority());
	}

	@Test
	void escalationCreatesAutoEscalateAuditEntry() throws Exception {
		AuthContext admin = registerAdmin();
		JsonNode project = createProject(admin.token(), admin.userId(), "AuditEsc-" + uniqueId());
		JsonNode ticket = createOverdueTicket(admin.token(), project.get("id").asLong(), "LOW");
		long ticketId = ticket.get("id").asLong();

		escalationScheduler.escalateOverdueTickets();

		mockMvc.perform(get("/audit-logs")
						.header("Authorization", "Bearer " + admin.token())
						.param("entityType", "TICKET")
						.param("entityId", String.valueOf(ticketId))
						.param("action", "AUTO_ESCALATE"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].action").value("AUTO_ESCALATE"))
				.andExpect(jsonPath("$[0].actor").value("SYSTEM"));
	}

	private JsonNode createOverdueTicket(String token, long projectId, String priority) throws Exception {
		Instant pastDue = Instant.now().minus(1, ChronoUnit.DAYS);
		var result = mockMvc.perform(post("/tickets")
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "title": "Overdue-%s",
								  "description": "Past due",
								  "priority": "%s",
								  "type": "BUG",
								  "projectId": %d,
								  "dueDate": "%s"
								}
								""".formatted(uniqueId(), priority, projectId, pastDue.toString())))
				.andExpect(status().isOk())
				.andReturn();
		return objectMapper.readTree(result.getResponse().getContentAsString());
	}
}

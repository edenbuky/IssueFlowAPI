package com.att.tdp.issueflow;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import java.nio.charset.StandardCharsets;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MvcResult;

class TicketCsvIntegrationTest extends AbstractIntegrationTest {

	@Test
	void exportProducesCsvWithRequiredColumns() throws Exception {
		AuthContext admin = registerAdmin();
		JsonNode project = createProject(admin.token(), admin.userId(), "Export-" + uniqueId());
		long projectId = project.get("id").asLong();
		createTicket(admin.token(), projectId, "Bug-" + uniqueId());

		MvcResult result = mockMvc.perform(get("/tickets/export")
						.param("projectId", String.valueOf(projectId))
						.header("Authorization", "Bearer " + admin.token()))
				.andExpect(status().isOk())
				.andExpect(header().string("Content-Type", containsString("text/csv")))
				.andReturn();

		try (CSVParser parser = CSVParser.parse(
				result.getResponse().getContentAsString(StandardCharsets.UTF_8),
				CSVFormat.DEFAULT.builder().setHeader().setSkipHeaderRecord(true).build())) {
			var records = parser.getRecords();
			org.junit.jupiter.api.Assertions.assertEquals(1, records.size());
			var record = records.getFirst();
			org.junit.jupiter.api.Assertions.assertNotNull(record.get("id"));
			org.junit.jupiter.api.Assertions.assertNotNull(record.get("title"));
			org.junit.jupiter.api.Assertions.assertEquals("TODO", record.get("status"));
			org.junit.jupiter.api.Assertions.assertEquals("HIGH", record.get("priority"));
			org.junit.jupiter.api.Assertions.assertEquals("BUG", record.get("type"));
		}
	}

	@Test
	void exportImportRoundTripPreservesCommasAndQuotes() throws Exception {
		AuthContext admin = registerAdmin();
		JsonNode sourceProject = createProject(admin.token(), admin.userId(), "Source-" + uniqueId());
		long sourceProjectId = sourceProject.get("id").asLong();
		String title = "Comma ticket-" + uniqueId();
		String description = "Say \"hello\", world";

		var createBody = objectMapper.createObjectNode();
		createBody.put("title", title);
		createBody.put("description", description);
		createBody.put("priority", "MEDIUM");
		createBody.put("type", "BUG");
		createBody.put("projectId", sourceProjectId);

		mockMvc.perform(post("/tickets")
						.header("Authorization", "Bearer " + admin.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(objectMapper.writeValueAsString(createBody)))
				.andExpect(status().isOk());

		MvcResult exportResult = mockMvc.perform(get("/tickets/export")
						.param("projectId", String.valueOf(sourceProjectId))
						.header("Authorization", "Bearer " + admin.token()))
				.andExpect(status().isOk())
				.andReturn();

		JsonNode targetProject = createProject(admin.token(), admin.userId(), "Target-" + uniqueId());
		long targetProjectId = targetProject.get("id").asLong();

		MockMultipartFile csvFile = new MockMultipartFile(
				"file",
				"tickets.csv",
				"text/csv",
				exportResult.getResponse().getContentAsByteArray());

		mockMvc.perform(multipart("/tickets/import")
						.file(csvFile)
						.param("projectId", String.valueOf(targetProjectId))
						.header("Authorization", "Bearer " + admin.token()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.created").value(1))
				.andExpect(jsonPath("$.failed").value(0))
				.andExpect(jsonPath("$.errors", hasSize(0)));

		mockMvc.perform(get("/tickets")
						.param("projectId", String.valueOf(targetProjectId))
						.header("Authorization", "Bearer " + admin.token()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].title").value(title))
				.andExpect(jsonPath("$[0].description").value(description))
				.andExpect(jsonPath("$[0].status").value("TODO"))
				.andExpect(jsonPath("$[0].priority").value("MEDIUM"))
				.andExpect(jsonPath("$[0].type").value("BUG"));
	}

	@Test
	void importReportsMalformedRowsInErrors() throws Exception {
		AuthContext admin = registerAdmin();
		JsonNode project = createProject(admin.token(), admin.userId(), "Import-" + uniqueId());
		long projectId = project.get("id").asLong();

		String csv = """
				id,title,description,status,priority,type,assigneeId
				,Valid ticket,desc,DONE,HIGH,BUG,
				,Bad ticket,desc,DONE,NOT_A_PRIORITY,BUG,
				,,desc,DONE,HIGH,BUG,
				""";

		MockMultipartFile csvFile = new MockMultipartFile(
				"file",
				"tickets.csv",
				"text/csv",
				csv.getBytes(StandardCharsets.UTF_8));

		mockMvc.perform(multipart("/tickets/import")
						.file(csvFile)
						.param("projectId", String.valueOf(projectId))
						.header("Authorization", "Bearer " + admin.token()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.created").value(1))
				.andExpect(jsonPath("$.failed").value(2))
				.andExpect(jsonPath("$.errors", hasSize(2)));
	}

	@Test
	void importRejectsDuplicateRowsWithinProject() throws Exception {
		AuthContext admin = registerAdmin();
		JsonNode project = createProject(admin.token(), admin.userId(), "DupCsv-" + uniqueId());
		long projectId = project.get("id").asLong();

		String csv = """
				id,title,description,status,priority,type,assigneeId
				,Shared title,Shared description,TODO,HIGH,BUG,
				,Shared title,Shared description,TODO,LOW,FEATURE,
				""";

		MockMultipartFile csvFile = new MockMultipartFile(
				"file",
				"tickets.csv",
				"text/csv",
				csv.getBytes(StandardCharsets.UTF_8));

		mockMvc.perform(multipart("/tickets/import")
						.file(csvFile)
						.param("projectId", String.valueOf(projectId))
						.header("Authorization", "Bearer " + admin.token()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.created").value(1))
				.andExpect(jsonPath("$.failed").value(1))
				.andExpect(jsonPath("$.errors[0]")
						.value(containsString("same title and description already exists in this project")));
	}

	@Test
	void importWarnsOnInvalidAssigneeButCreatesRow() throws Exception {
		AuthContext admin = registerAdmin();
		AuthContext dev = registerDeveloper();
		JsonNode project = createProject(admin.token(), admin.userId(), "Warn-" + uniqueId());
		long projectId = project.get("id").asLong();
		addProjectMember(admin.token(), projectId, dev.userId());

		String csv = """
				id,title,description,status,priority,type,assigneeId
				,Warn ticket,desc,IN_PROGRESS,HIGH,BUG,999999
				""";

		MockMultipartFile csvFile = new MockMultipartFile(
				"file",
				"tickets.csv",
				"text/csv",
				csv.getBytes(StandardCharsets.UTF_8));

		mockMvc.perform(multipart("/tickets/import")
						.file(csvFile)
						.param("projectId", String.valueOf(projectId))
						.header("Authorization", "Bearer " + admin.token()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.created").value(1))
				.andExpect(jsonPath("$.failed").value(0))
				.andExpect(jsonPath("$.warnings[0]").value(containsString("assignee user 999999")));
	}

	@Test
	void importHonorsStatusColumn() throws Exception {
		AuthContext admin = registerAdmin();
		JsonNode project = createProject(admin.token(), admin.userId(), "StatusCsv-" + uniqueId());
		long projectId = project.get("id").asLong();

		String csv = """
				id,title,description,status,priority,type,assigneeId
				,Status ticket,desc,IN_REVIEW,HIGH,BUG,
				""";

		MockMultipartFile csvFile = new MockMultipartFile(
				"file",
				"tickets.csv",
				"text/csv",
				csv.getBytes(StandardCharsets.UTF_8));

		mockMvc.perform(multipart("/tickets/import")
						.file(csvFile)
						.param("projectId", String.valueOf(projectId))
						.header("Authorization", "Bearer " + admin.token()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.created").value(1));

		mockMvc.perform(get("/tickets").param("projectId", String.valueOf(projectId))
						.header("Authorization", "Bearer " + admin.token()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].status").value("IN_REVIEW"));
	}

	@Test
	void importCreatesAuditLogEntries() throws Exception {
		AuthContext admin = registerAdmin();
		JsonNode project = createProject(admin.token(), admin.userId(), "AuditCsv-" + uniqueId());
		long projectId = project.get("id").asLong();

		String csv = """
				id,title,description,status,priority,type,assigneeId
				,Imported ticket,desc,DONE,HIGH,BUG,
				""";

		MockMultipartFile csvFile = new MockMultipartFile(
				"file",
				"tickets.csv",
				"text/csv",
				csv.getBytes(StandardCharsets.UTF_8));

		mockMvc.perform(multipart("/tickets/import")
						.file(csvFile)
						.param("projectId", String.valueOf(projectId))
						.header("Authorization", "Bearer " + admin.token()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.created").value(1));

		MvcResult ticketsResult = mockMvc.perform(get("/tickets")
						.param("projectId", String.valueOf(projectId))
						.header("Authorization", "Bearer " + admin.token()))
				.andExpect(status().isOk())
				.andReturn();

		long ticketId = objectMapper.readTree(ticketsResult.getResponse().getContentAsString())
				.get(0).get("id").asLong();

		mockMvc.perform(get("/audit-logs")
						.header("Authorization", "Bearer " + admin.token())
						.param("entityType", "TICKET")
						.param("entityId", String.valueOf(ticketId))
						.param("action", "CREATE"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].entityId").value(ticketId))
				.andExpect(jsonPath("$[0].action").value("CREATE"));
	}
}

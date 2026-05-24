package com.att.tdp.issueflow.repository;

import com.att.tdp.issueflow.domain.Ticket;
import com.att.tdp.issueflow.domain.TicketStatus;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TicketRepository extends JpaRepository<Ticket, Long> {

	List<Ticket> findByProjectIdAndDeletedAtIsNull(Long projectId);

	Optional<Ticket> findByIdAndDeletedAtIsNull(Long id);

	List<Ticket> findByProjectIdAndDeletedAtIsNotNull(Long projectId);

	@Query("""
			SELECT t FROM Ticket t
			JOIN Project p ON p.id = t.projectId
			WHERE t.deletedAt IS NULL
			  AND p.deletedAt IS NULL
			  AND t.status <> com.att.tdp.issueflow.domain.TicketStatus.DONE
			  AND t.dueDate IS NOT NULL
			  AND t.dueDate < :now
			""")
	List<Ticket> findOverdueTickets(@Param("now") Instant now);

	@Query("""
			SELECT COUNT(t) FROM Ticket t
			WHERE t.projectId = :projectId
			  AND t.assigneeId = :userId
			  AND t.status <> :doneStatus
			  AND t.deletedAt IS NULL
			""")
	long countOpenTicketsForUserInProject(
			@Param("projectId") Long projectId,
			@Param("userId") Long userId,
			@Param("doneStatus") TicketStatus doneStatus);

	boolean existsByProjectIdAndTitleAndDescriptionAndDeletedAtIsNull(
			Long projectId, String title, String description);

	boolean existsByProjectIdAndTitleAndDescriptionAndDeletedAtIsNullAndIdNot(
			Long projectId, String title, String description, Long id);

	boolean existsByAssigneeIdAndStatusNotAndDeletedAtIsNull(Long assigneeId, TicketStatus status);
}

package com.att.tdp.issueflow.repository;

import com.att.tdp.issueflow.domain.TicketDependency;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TicketDependencyRepository extends JpaRepository<TicketDependency, Long> {

	List<TicketDependency> findByTicketId(Long ticketId);

	Optional<TicketDependency> findByTicketIdAndBlockerId(Long ticketId, Long blockerId);

	boolean existsByTicketIdAndBlockerId(Long ticketId, Long blockerId);

	void deleteByTicketIdAndBlockerId(Long ticketId, Long blockerId);
}

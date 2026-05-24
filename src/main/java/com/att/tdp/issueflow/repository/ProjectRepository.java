package com.att.tdp.issueflow.repository;

import com.att.tdp.issueflow.domain.Project;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProjectRepository extends JpaRepository<Project, Long> {

	List<Project> findByDeletedAtIsNull();

	Optional<Project> findByIdAndDeletedAtIsNull(Long id);

	List<Project> findByDeletedAtIsNotNull();

	List<Project> findByOwnerIdAndDeletedAtIsNull(Long ownerId);

	boolean existsByOwnerIdAndDeletedAtIsNull(Long ownerId);
}

package com.att.tdp.issueflow.repository;

import com.att.tdp.issueflow.domain.ProjectMember;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProjectMemberRepository extends JpaRepository<ProjectMember, Long> {

	List<ProjectMember> findByProjectId(Long projectId);

	boolean existsByProjectIdAndUserId(Long projectId, Long userId);

	List<ProjectMember> findByUserId(Long userId);

	void deleteByProjectIdAndUserId(Long projectId, Long userId);

	void deleteByUserId(Long userId);
}

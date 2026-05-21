package com.att.tdp.issueflow.repository;

import com.att.tdp.issueflow.domain.Mention;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MentionRepository extends JpaRepository<Mention, Long> {

	List<Mention> findByCommentId(Long commentId);

	void deleteByCommentId(Long commentId);

	List<Mention> findByUserId(Long userId);
}

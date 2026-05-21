package com.att.tdp.issueflow.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "mentions", uniqueConstraints = @UniqueConstraint(columnNames = { "comment_id", "user_id" }))
@Getter
@Setter
@NoArgsConstructor
public class Mention {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "comment_id", nullable = false)
	private Long commentId;

	@Column(name = "user_id", nullable = false)
	private Long userId;

	public Mention(Long commentId, Long userId) {
		this.commentId = commentId;
		this.userId = userId;
	}
}

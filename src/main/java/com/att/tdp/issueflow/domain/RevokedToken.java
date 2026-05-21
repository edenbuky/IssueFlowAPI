package com.att.tdp.issueflow.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "revoked_tokens")
@Getter
@Setter
@NoArgsConstructor
public class RevokedToken {

	@Id
	@Column(nullable = false)
	private String jti;

	@Column(nullable = false)
	private Instant expiresAt;

	public RevokedToken(String jti, Instant expiresAt) {
		this.jti = jti;
		this.expiresAt = expiresAt;
	}
}

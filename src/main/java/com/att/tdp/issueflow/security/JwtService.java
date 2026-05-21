package com.att.tdp.issueflow.security;

import com.att.tdp.issueflow.config.AppProperties;
import com.att.tdp.issueflow.domain.User;
import com.att.tdp.issueflow.repository.RevokedTokenRepository;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;
import javax.crypto.SecretKey;
import org.springframework.stereotype.Service;

@Service
public class JwtService {

	private final SecretKey signingKey;
	private final long expirationSeconds;
	private final RevokedTokenRepository revokedTokenRepository;

	public JwtService(AppProperties appProperties, RevokedTokenRepository revokedTokenRepository) {
		this.signingKey = Keys.hmacShaKeyFor(appProperties.jwt().secret().getBytes(StandardCharsets.UTF_8));
		this.expirationSeconds = appProperties.jwt().expirationSeconds();
		this.revokedTokenRepository = revokedTokenRepository;
	}

	public String generateToken(User user) {
		Instant now = Instant.now();
		Instant expiry = now.plusSeconds(expirationSeconds);
		return Jwts.builder()
				.subject(user.getUsername())
				.id(UUID.randomUUID().toString())
				.issuedAt(Date.from(now))
				.expiration(Date.from(expiry))
				.signWith(signingKey)
				.compact();
	}

	public Claims parseToken(String token) {
		return Jwts.parser()
				.verifyWith(signingKey)
				.build()
				.parseSignedClaims(token)
				.getPayload();
	}

	public boolean isTokenRevoked(String jti) {
		return revokedTokenRepository.existsById(jti);
	}

	public long getExpirationSeconds() {
		return expirationSeconds;
	}
}

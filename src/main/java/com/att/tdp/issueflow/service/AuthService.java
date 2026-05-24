package com.att.tdp.issueflow.service;

import com.att.tdp.issueflow.domain.RevokedToken;
import com.att.tdp.issueflow.dto.LoginRequest;
import com.att.tdp.issueflow.dto.LoginResponse;
import com.att.tdp.issueflow.dto.UserResponse;
import com.att.tdp.issueflow.repository.RevokedTokenRepository;
import com.att.tdp.issueflow.repository.UserRepository;
import com.att.tdp.issueflow.security.AuthenticatedUser;
import com.att.tdp.issueflow.security.JwtService;
import io.jsonwebtoken.Claims;
import java.time.Instant;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class AuthService {

	private final UserRepository userRepository;
	private final PasswordEncoder passwordEncoder;
	private final JwtService jwtService;
	private final RevokedTokenRepository revokedTokenRepository;

	public AuthService(
			UserRepository userRepository,
			PasswordEncoder passwordEncoder,
			JwtService jwtService,
			RevokedTokenRepository revokedTokenRepository) {
		this.userRepository = userRepository;
		this.passwordEncoder = passwordEncoder;
		this.jwtService = jwtService;
		this.revokedTokenRepository = revokedTokenRepository;
	}

	public LoginResponse login(LoginRequest request) {
		var user = userRepository.findByUsername(request.username())
				.orElseThrow(() -> new BadCredentialsException("Invalid credentials"));
		if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
			throw new BadCredentialsException("Invalid credentials");
		}
		String token = jwtService.generateToken(user);
		return new LoginResponse(token, "Bearer", jwtService.getExpirationSeconds());
	}

	public void logout(String bearerToken) {
		if (bearerToken == null || !bearerToken.startsWith("Bearer ")) {
			return;
		}
		String token = bearerToken.substring(7);
		Claims claims = jwtService.parseToken(token);
		String jti = claims.getId();
		if (revokedTokenRepository.existsById(jti)) {
			return;
		}
		Instant expiresAt = claims.getExpiration().toInstant();
		revokedTokenRepository.save(new RevokedToken(jti, expiresAt));
	}

	@Transactional(readOnly = true)
	public UserResponse currentUser() {
		var authentication = SecurityContextHolder.getContext().getAuthentication();
		if (authentication == null || !(authentication.getPrincipal() instanceof AuthenticatedUser authenticatedUser)) {
			throw new BadCredentialsException("Not authenticated");
		}
		return UserResponse.from(authenticatedUser.getUser());
	}
}

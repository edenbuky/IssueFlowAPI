package com.att.tdp.issueflow.repository;

import com.att.tdp.issueflow.domain.User;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<User, Long> {

	Optional<User> findByUsername(String username);

	Optional<User> findByUsernameIgnoreCase(String username);

	boolean existsByUsername(String username);

	boolean existsByEmail(String email);
}

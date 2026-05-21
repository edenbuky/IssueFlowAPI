package com.att.tdp.issueflow.service;

import com.att.tdp.issueflow.domain.User;
import com.att.tdp.issueflow.exception.UnknownMentionException;
import com.att.tdp.issueflow.repository.UserRepository;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;

@Service
public class MentionService {

	private static final Pattern MENTION_PATTERN = Pattern.compile("@([A-Za-z0-9_]+)");

	private final UserRepository userRepository;

	public MentionService(UserRepository userRepository) {
		this.userRepository = userRepository;
	}

	public List<User> resolveMentionedUsers(String content) {
		Set<String> tokens = extractMentionTokens(content);
		if (tokens.isEmpty()) {
			return List.of();
		}

		List<User> resolved = new ArrayList<>();
		List<String> unknown = new ArrayList<>();

		for (String token : tokens) {
			userRepository.findByUsernameIgnoreCase(token)
					.ifPresentOrElse(resolved::add, () -> unknown.add("@" + token));
		}

		if (!unknown.isEmpty()) {
			throw new UnknownMentionException(unknown);
		}

		return resolved;
	}

	private Set<String> extractMentionTokens(String content) {
		Set<String> tokens = new LinkedHashSet<>();
		Matcher matcher = MENTION_PATTERN.matcher(content);
		while (matcher.find()) {
			tokens.add(matcher.group(1).toLowerCase(Locale.ROOT));
		}
		return tokens;
	}
}

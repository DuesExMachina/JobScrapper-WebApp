package com.jobscrapper.user;

import java.security.Principal;
import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/orchestrator/user")
public class UserController {

	private final UserService userService;

	public UserController(UserService userService) {
		this.userService = userService;
	}

	@GetMapping("/me")
	public Map<String, Object> currentUser(Principal principal) {
		User user = userService.requireByEmail(principal.getName());
		return Map.of(
				"email", user.getEmail(),
				"name", user.getName(),
				"role", user.getRole());
	}
}
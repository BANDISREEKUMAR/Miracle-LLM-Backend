package com.miraclesoft.chatapplication.service;

import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.miraclesoft.chatapplication.dto.AuthResponse;
import com.miraclesoft.chatapplication.dto.LoginRequest;
import com.miraclesoft.chatapplication.dto.RegisterRequest;
import com.miraclesoft.chatapplication.dto.UserResponse;
import com.miraclesoft.chatapplication.entity.User;
import com.miraclesoft.chatapplication.entity.UserRole;
import com.miraclesoft.chatapplication.exception.EmailAlreadyExistsException;
import com.miraclesoft.chatapplication.repository.UserRepository;
import com.miraclesoft.chatapplication.security.JwtService;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class AuthService {

	private final UserRepository userRepository;
	private final PasswordEncoder passwordEncoder;
	private final AuthenticationManager authenticationManager;
	private final JwtService jwtService;

	@Transactional
	public AuthResponse register(RegisterRequest request) {
		String email = request.email().trim().toLowerCase();
		if (userRepository.existsByEmail(email)) {
			throw new EmailAlreadyExistsException("An account already exists with this email");
		}
		User user = new User();
		user.setFullName(request.fullName().trim());
		user.setEmail(email);
		user.setPassword(passwordEncoder.encode(request.password()));
		user.setRole(UserRole.USER);
		User savedUser = userRepository.save(user);
		var userDetails = new org.springframework.security.core.userdetails.User(savedUser.getEmail(),
				savedUser.getPassword(),
				java.util.List.of(new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_USER")));
		String token = jwtService.generateToken(userDetails);
		return new AuthResponse(token, "Bearer", UserResponse.from(savedUser));
	}

	public AuthResponse login(LoginRequest request) {
		String email = request.email().trim().toLowerCase();
		authenticationManager.authenticate(new UsernamePasswordAuthenticationToken(email, request.password()));
		User user = userRepository.findByEmail(email).orElseThrow(() -> new IllegalStateException("User not found"));
		var userDetails = new org.springframework.security.core.userdetails.User(user.getEmail(), user.getPassword(),
				java.util.List.of(new org.springframework.security.core.authority.SimpleGrantedAuthority(
						"ROLE_" + user.getRole().name())));
		String token = jwtService.generateToken(userDetails);
		return new AuthResponse(token, "Bearer", UserResponse.from(user));
	}
}
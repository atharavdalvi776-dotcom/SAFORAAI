package com.safora.api.service;

import com.safora.api.config.JwtProperties;
import com.safora.api.config.RegionProperties;
import com.safora.api.dto.AuthResponse;
import com.safora.api.dto.LoginRequest;
import com.safora.api.dto.RegisterRequest;
import com.safora.api.dto.UpdateProfileRequest;
import com.safora.api.dto.UserProfileResponse;
import com.safora.api.exception.ResourceNotFoundException;
import com.safora.api.model.RefreshToken;
import com.safora.api.model.User;
import com.safora.api.repository.RefreshTokenRepository;
import com.safora.api.repository.UserRepository;
import com.safora.api.security.JwtService;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Handles user registration, authentication, JWT/refresh-token rotation, and profile updates.
 * Never logs passwords, raw tokens, or private user details.
 */
@Service
@Transactional(readOnly = true)
public class AuthService {

	private static final Logger log = LoggerFactory.getLogger(AuthService.class);
	private static final SecureRandom SECURE_RANDOM = new SecureRandom();

	private final UserRepository userRepository;
	private final RefreshTokenRepository refreshTokenRepository;
	private final PasswordEncoder passwordEncoder;
	private final JwtService jwtService;
	private final JwtProperties jwtProperties;
	private final RegionProperties regionProperties;

	public AuthService(
			UserRepository userRepository,
			RefreshTokenRepository refreshTokenRepository,
			PasswordEncoder passwordEncoder,
			JwtService jwtService,
			JwtProperties jwtProperties,
			RegionProperties regionProperties) {
		this.userRepository = userRepository;
		this.refreshTokenRepository = refreshTokenRepository;
		this.passwordEncoder = passwordEncoder;
		this.jwtService = jwtService;
		this.jwtProperties = jwtProperties;
		this.regionProperties = regionProperties;
	}

	@Transactional
	public AuthResponse register(RegisterRequest request) {
		String normalizedEmail = request.email().trim().toLowerCase(Locale.ROOT);
		if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
			throw new IllegalArgumentException("An account with this email already exists");
		}
		String cityCode = resolveCityCode(request.preferredCityCode());
		User user = new User(
				request.fullName().trim(),
				normalizedEmail,
				passwordEncoder.encode(request.password()),
				request.phone() == null ? null : request.phone().trim(),
				cityCode);
		User saved = userRepository.save(user);
		log.info("user_registered user_id={} city_code={}", saved.getId(), cityCode);
		return issueTokens(saved);
	}

	@Transactional
	public AuthResponse login(LoginRequest request) {
		String normalizedEmail = request.email().trim().toLowerCase(Locale.ROOT);
		User user = userRepository.findByEmailIgnoreCase(normalizedEmail)
				.orElseThrow(() -> new IllegalArgumentException("Invalid email or password"));
		if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
			throw new IllegalArgumentException("Invalid email or password");
		}
		log.info("user_logged_in user_id={}", user.getId());
		return issueTokens(user);
	}

	@Transactional
	public AuthResponse refresh(String rawRefreshToken) {
		String hash = sha256Hex(rawRefreshToken);
		RefreshToken existing = refreshTokenRepository.findByTokenHash(hash)
				.orElseThrow(() -> new IllegalArgumentException("Invalid refresh token"));

		if (existing.isRevoked() || existing.getExpiresAt().isBefore(Instant.now())) {
			throw new IllegalArgumentException("Refresh token expired or revoked");
		}
		existing.setRevoked(true);
		refreshTokenRepository.save(existing);

		return issueTokens(existing.getUser());
	}

	@Transactional
	public void logout(String rawRefreshToken) {
		String hash = sha256Hex(rawRefreshToken);
		refreshTokenRepository.findByTokenHash(hash).ifPresent(token -> {
			token.setRevoked(true);
			refreshTokenRepository.save(token);
		});
	}

	public UserProfileResponse getProfile(Long userId) {
		User user = userRepository.findById(userId)
				.orElseThrow(() -> new ResourceNotFoundException("User not found"));
		return toProfile(user);
	}

	@Transactional
	public UserProfileResponse updateProfile(Long userId, UpdateProfileRequest request) {
		User user = userRepository.findById(userId)
				.orElseThrow(() -> new ResourceNotFoundException("User not found"));
		user.setFullName(request.fullName().trim());
		user.setPhone(request.phone() == null ? null : request.phone().trim());
		if (request.preferredCityCode() != null && !request.preferredCityCode().isBlank()) {
			user.setPreferredCityCode(resolveCityCode(request.preferredCityCode()));
		}
		return toProfile(userRepository.save(user));
	}

	private AuthResponse issueTokens(User user) {
		String accessToken = jwtService.generateAccessToken(user);
		String rawRefreshToken = generateOpaqueToken();
		RefreshToken entity = new RefreshToken(
				user,
				sha256Hex(rawRefreshToken),
				Instant.now().plusMillis(jwtProperties.refreshTokenExpirationMs()));
		refreshTokenRepository.save(entity);
		return new AuthResponse(accessToken, rawRefreshToken, "Bearer", toProfile(user));
	}

	private UserProfileResponse toProfile(User user) {
		return new UserProfileResponse(
				user.getId(),
				user.getFullName(),
				user.getEmail(),
				user.getPhone(),
				user.getPreferredCityCode(),
				user.getRole(),
				user.getCreatedAt());
	}

	private String resolveCityCode(String requested) {
		if (requested == null || requested.isBlank()) {
			return regionProperties.defaultCityCode();
		}
		return requested.trim().toLowerCase(Locale.ROOT);
	}

	private String generateOpaqueToken() {
		byte[] bytes = new byte[32];
		SECURE_RANDOM.nextBytes(bytes);
		return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
	}

	private String sha256Hex(String input) {
		try {
			MessageDigest digest = MessageDigest.getInstance("SHA-256");
			byte[] hash = digest.digest(input.getBytes(StandardCharsets.UTF_8));
			return HexFormat.of().formatHex(hash);
		} catch (NoSuchAlgorithmException ex) {
			throw new IllegalStateException("SHA-256 unavailable", ex);
		}
	}
}

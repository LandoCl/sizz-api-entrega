package com.zigzag.sizz.auth.service;

import java.time.Instant;
import java.util.UUID;

import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import com.zigzag.sizz.user.model.User;
import com.zigzag.sizz.security.JwtProperties;

@Service
public class JwtService {

	private final JwtEncoder encoder;
	private final JwtProperties properties;

	public JwtService(JwtEncoder encoder, JwtProperties properties) {
		this.encoder = encoder;
		this.properties = properties;
	}

	public String createAccessToken(User user, Instant now) {
		var claims = JwtClaimsSet.builder()
				.issuer("sizz")
				.subject(user.getEmail())
				.claim("uid", user.getId().toString())
				.claim("role", user.getRole().toString())
				.issuedAt(now)
				.expiresAt(now.plus(properties.accessTokenTtl()))
				.id(UUID.randomUUID().toString())
				.build();
		return encoder.encode(JwtEncoderParameters.from(claims)).getTokenValue();
	}
}

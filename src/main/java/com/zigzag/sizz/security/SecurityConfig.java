package com.zigzag.sizz.security;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import jakarta.servlet.http.HttpServletResponse;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.http.HttpMethod;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;

@Configuration
@EnableConfigurationProperties(JwtProperties.class)
@EnableMethodSecurity
public class SecurityConfig {

	@Bean
	SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
		http
				.cors(Customizer.withDefaults())
				.csrf(csrf -> csrf.disable())
				.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
				.authorizeHttpRequests(auth -> auth
						.requestMatchers("/", "/api", "/api/auth/**", "/v3/api-docs/**", "/swagger-ui/**",
								"/swagger-ui.html")
						.permitAll()
						.requestMatchers(HttpMethod.GET, "/api/events", "/api/events/*",
								"/api/scholarships/public-calls","/api/events/*/images/*","/api/events/*/form")
						.permitAll()
						.requestMatchers("/api/public/tickets/guide-capacity", "/api/public/tickets/guide-access/**")
						.hasAnyRole("ADMIN", "GUIDE")
						.requestMatchers(HttpMethod.GET, "/api/public/tickets/**").permitAll()
						.requestMatchers(HttpMethod.POST, "/api/events/*/registrations").permitAll()
						.requestMatchers("/api/internal/k40/**").permitAll()
						.requestMatchers("/api/scholarships/open-calls", "/api/scholarships/applications/**",
								"/api/scholarships/grants/*/months", "/api/scholarships/my-grants")
						.authenticated()
						.requestMatchers("/api/admin/**").hasRole("ADMIN")
						.requestMatchers(HttpMethod.GET, "/api/ticketboot/dashboard/sales").hasAnyRole("ADMIN", "CASHIER", "GUIDE")
						.requestMatchers("/api/ticketboot/**").hasAnyRole("ADMIN", "CASHIER")
						.requestMatchers("/api/scholarships/forms", "/api/scholarships/forms/**",
								"/api/scholarships/periods", "/api/scholarships/periods/**",
								"/api/scholarships/categories", "/api/scholarships/categories/*",
								"/api/scholarships/calls", "/api/scholarships/calls/*",
								"/api/scholarships/calls/*/status", "/api/scholarships/calls/*/forms",
								"/api/scholarships/admin/calls/*/applications",
								"/api/scholarships/admin/applications/*/files/*/review")
						.hasAnyRole("ADMIN", "SCHOLARSHIP_MANAGER")
						.requestMatchers("/api/scholarships/**").hasRole("ADMIN")
						.requestMatchers("/api/portal/**").permitAll()
						.anyRequest().authenticated())
				.exceptionHandling(errors -> errors
						.authenticationEntryPoint((request, response, exception) -> unauthorized(response))
						.accessDeniedHandler((request, response, exception) -> forbidden(response)))
				.oauth2ResourceServer(oauth2 -> oauth2
						.jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter()))
						.authenticationEntryPoint((request, response, exception) -> unauthorized(response)));
		return http.build();
	}

	@Bean
	CorsConfigurationSource corsConfigurationSource(
			@Value("${security.cors.allowed-origins}") List<String> allowedOrigins) {
		var config = new CorsConfiguration();
		config.setAllowedOriginPatterns(allowedOrigins);
		config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
		config.setAllowedHeaders(List.of("*"));
		config.setAllowCredentials(true);
		var source = new UrlBasedCorsConfigurationSource();
		source.registerCorsConfiguration("/api/**", config);
		return source;
	}

	@Bean
	PasswordEncoder passwordEncoder() {
		return PasswordEncoderFactories.createDelegatingPasswordEncoder();
	}

	@Bean
	JwtEncoder jwtEncoder(JwtProperties properties) {
		return NimbusJwtEncoder.withSecretKey(secretKey(properties)).algorithm(MacAlgorithm.HS256).build();
	}

	@Bean
	JwtDecoder jwtDecoder(JwtProperties properties) {
		var decoder = NimbusJwtDecoder.withSecretKey(secretKey(properties)).macAlgorithm(MacAlgorithm.HS256).build();
		decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer("sizz"));
		return decoder;
	}

	@Bean
	public JwtAuthenticationConverter jwtAuthenticationConverter() {
		var grantedAuthoritiesConverter = new JwtGrantedAuthoritiesConverter();
		grantedAuthoritiesConverter.setAuthoritiesClaimName("role");
		grantedAuthoritiesConverter.setAuthorityPrefix("ROLE_");

		var jwtConverter = new JwtAuthenticationConverter();
		jwtConverter.setJwtGrantedAuthoritiesConverter(grantedAuthoritiesConverter);
		return jwtConverter;
	}

	private SecretKey secretKey(JwtProperties properties) {
		return new SecretKeySpec(properties.secret().getBytes(StandardCharsets.UTF_8), "HmacSHA256");
	}

	private void unauthorized(HttpServletResponse response) throws IOException {
		writeError(response, HttpServletResponse.SC_UNAUTHORIZED,
				"{\"code\":\"UNAUTHORIZED\",\"message\":\"Inicia sesión para continuar.\",\"details\":[]}");
	}

	private void forbidden(HttpServletResponse response) throws IOException {
		writeError(response, HttpServletResponse.SC_FORBIDDEN,
				"{\"code\":\"ACCESS_DENIED\",\"message\":\"No tienes permiso para realizar esta acción.\",\"details\":[]}");
	}

	private void writeError(HttpServletResponse response, int status, String body) throws IOException {
		response.setStatus(status);
		response.setContentType(MediaType.APPLICATION_JSON_VALUE);
		response.setCharacterEncoding(StandardCharsets.UTF_8.name());
		response.getWriter().write(body);
	}
}

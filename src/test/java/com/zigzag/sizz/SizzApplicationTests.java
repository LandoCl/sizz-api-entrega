package com.zigzag.sizz;

import com.zigzag.sizz.scholarship.repository.ScholarshipGrantRepository;
import jakarta.persistence.EntityManager;
import org.springframework.transaction.annotation.Transactional;
import com.zigzag.sizz.scholarship.model.ScholarshipPeriod;
import com.zigzag.sizz.scholarship.model.ScholarshipCategory;
import com.zigzag.sizz.scholarship.model.ScholarshipCall;
import com.zigzag.sizz.scholarship.model.ScholarshipGrant;
import com.zigzag.sizz.scholarship.model.ScholarshipDynamicForm;
import com.zigzag.sizz.scholarship.model.ScholarshipFormVersion;
import com.zigzag.sizz.scholarship.model.ScholarshipCallForm;
import com.zigzag.sizz.scholarship.model.ApplicationType;
import com.zigzag.sizz.scholarship.model.CallStatus;
import com.zigzag.sizz.scholarship.model.FormPurpose;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.regex.Pattern;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import com.zigzag.sizz.auth.model.VerificationCode;
import com.zigzag.sizz.auth.repository.VerificationCodeRepository;
import com.zigzag.sizz.auth.service.JwtService;
import com.zigzag.sizz.user.model.Role;
import com.zigzag.sizz.user.model.User;
import com.zigzag.sizz.user.repository.UserRepository;

@SpringBootTest(properties = {
		"spring.datasource.url=jdbc:h2:mem:sizz;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
		"spring.datasource.driver-class-name=org.h2.Driver",
		"spring.datasource.username=sa",
		"spring.datasource.password=",
		"spring.flyway.enabled=false",
		"spring.jpa.hibernate.ddl-auto=create-drop",
		"security.jwt.secret=test-only-secret-for-sizz-ci-at-least-32-bytes",
		"security.jwt.access-token-ttl=15m",
		"security.jwt.refresh-token-ttl=30d",
		"integration.k40.api-key=test-k40-key"
})
@AutoConfigureMockMvc
class SizzApplicationTests {

	private static final Pattern ACCESS_TOKEN = Pattern.compile("\\\"accessToken\\\":\\\"([^\\\"]+)\\\"");
	private static final Pattern REFRESH_TOKEN = Pattern.compile("\\\"refreshToken\\\":\\\"([^\\\"]+)\\\"");

	@Autowired
	private MockMvc mvc;
	@Autowired
	private VerificationCodeRepository verificationCodes;
	@Autowired
	private JwtService jwtService;
	@Autowired
	private UserRepository users;

	@Autowired
	private EntityManager entityManager;
	@Autowired
	private ScholarshipGrantRepository scholarshipGrants;

	@Test
	@Transactional
	void openCallsAndGrantQueriesUseMappedRelationships() throws Exception {
		var now = Instant.now();
		var today = LocalDate.now();
		var admin = new User("query-admin@sizz.test", "Admin", "Query", "hash", Role.ADMIN, now);
		var student = new User("query-student@sizz.test", "Student", "Query", "hash", Role.USER, now);
		var renewing = new User("query-renewal@sizz.test", "Renewal", "Query", "hash", Role.USER, now);
		entityManager.persist(admin);
		entityManager.persist(student);
		entityManager.persist(renewing);
		var previous = new ScholarshipPeriod("Previous query period", today.minusMonths(6), today.minusMonths(1));
		var current = new ScholarshipPeriod("Current query period", today.minusDays(1), today.plusMonths(5));
		var category = new ScholarshipCategory("QUERY", "Query category", BigDecimal.TEN, BigDecimal.TEN);
		entityManager.persist(previous);
		entityManager.persist(current);
		entityManager.persist(category);
		var priorCall = new ScholarshipCall(previous, "Prior query call", previous.getStartDate(), previous.getEndDate(), 6, new BigDecimal("1000"), Set.of(ApplicationType.NEW_ENTRY), Set.of(category));
		var openCall = new ScholarshipCall(current, "Open query call", today.minusDays(1), today.plusDays(7), 6, new BigDecimal("1000"), Set.of(ApplicationType.NEW_ENTRY, ApplicationType.RENEWAL), Set.of(category));
		openCall.changeStatus(CallStatus.OPEN);
		entityManager.persist(priorCall);
		entityManager.persist(openCall);
		var grant = new ScholarshipGrant(priorCall, renewing, category, admin);
		entityManager.persist(grant);
		var form = new ScholarshipDynamicForm("Query form", FormPurpose.APPLICATION, admin, now);
		var first = new ScholarshipFormVersion(form, 1, now);
		var second = new ScholarshipFormVersion(form, 2, now);
		form.addVersion(first);
		form.addVersion(second);
		entityManager.persist(form);
		entityManager.persist(new ScholarshipCallForm(openCall, first, ApplicationType.NEW_ENTRY));
		entityManager.persist(new ScholarshipCallForm(openCall, second, ApplicationType.RENEWAL));
		entityManager.flush();
		entityManager.clear();
		mvc.perform(get("/api/scholarships/public-calls"))
				.andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(openCall.getId().toString()))
				.andExpect(jsonPath("$[0].applicationTypes", org.hamcrest.Matchers.containsInAnyOrder("NEW_ENTRY", "RENEWAL")))
				.andExpect(jsonPath("$[0].applicationType").doesNotExist())
				.andExpect(jsonPath("$[0].form").doesNotExist());
		mvc.perform(get("/api/scholarships/open-calls")).andExpect(status().isUnauthorized());
		mvc.perform(get("/api/scholarships/applications/mine")).andExpect(status().isUnauthorized());
		mvc.perform(post("/api/scholarships/applications").contentType(MediaType.APPLICATION_JSON)
				.content("{\"callId\":\"" + openCall.getId() + "\"}")).andExpect(status().isUnauthorized());
		assertThat(scholarshipGrants.existsByStudentIdAndPeriodId(renewing.getId(), previous.getId())).isTrue();
		assertThat(scholarshipGrants.existsByStudentIdAndPeriodId(student.getId(), current.getId())).isFalse();
		assertThat(scholarshipGrants.existsByStudentId(renewing.getId())).isTrue();
		assertThat(scholarshipGrants.existsByStudentId(student.getId())).isFalse();
		assertThat(scholarshipGrants.findAllByCallId(priorCall.getId())).hasSize(1);
		assertThat(scholarshipGrants.countByCallId(priorCall.getId())).isEqualTo(1);
		assertThat(scholarshipGrants.countByCallId(openCall.getId())).isZero();
		mvc.perform(get("/api/scholarships/open-calls").header("Authorization", "Bearer " + jwtService.createAccessToken(student, now)))
				.andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(openCall.getId().toString()))
				.andExpect(jsonPath("$[0].applicationType").value("NEW_ENTRY"))
				.andExpect(jsonPath("$[0].applicationTypes", org.hamcrest.Matchers.containsInAnyOrder("NEW_ENTRY", "RENEWAL")));
		mvc.perform(get("/api/scholarships/open-calls").header("Authorization", "Bearer " + jwtService.createAccessToken(renewing, now)))
				.andExpect(status().isOk()).andExpect(jsonPath("$[0].applicationType").value("RENEWAL"))
				.andExpect(jsonPath("$[0].applicationTypes", org.hamcrest.Matchers.containsInAnyOrder("NEW_ENTRY", "RENEWAL")));
	}

	@Test
	void studentCanReadOwnHoursRouteButCannotUseAdminRoutes() throws Exception {
		var now = Instant.now();
		var student = new User("student@sizz.test", "Student", "User", "hash", Role.USER, now);
		var token = jwtService.createAccessToken(student, now);

		mvc.perform(get("/api/scholarships/admin/calls")
				.header("Authorization", "Bearer " + token))
				.andExpect(status().isForbidden());
		mvc.perform(get("/api/scholarships/admin/grants/00000000-0000-0000-0000-000000000000/months")
				.header("Authorization", "Bearer " + token))
				.andExpect(status().isForbidden());

		mvc.perform(get("/api/scholarships/grants/00000000-0000-0000-0000-000000000000/months")
				.header("Authorization", "Bearer " + token))
				.andExpect(status().isNotFound());
		mvc.perform(get("/api/scholarships/my-grants").header("Authorization", "Bearer " + token))
				.andExpect(status().isOk()).andExpect(content().json("[]"));

		var admin = new User("admin@sizz.test", "Admin", "User", "hash", Role.ADMIN, now);
		var adminToken = jwtService.createAccessToken(admin, now);
		mvc.perform(get("/api/scholarships/categories")
				.header("Authorization", "Bearer " + adminToken))
				.andExpect(status().isOk());
	}

	@Test
	void scholarshipManagerCanManageCallsAndReviewDocumentsButCannotAssignRolesOrAwardGrants() throws Exception {
		var now = Instant.now();
		var manager = new User("manager@sizz.test", "Manager", "User", "hash", Role.SCHOLARSHIP_MANAGER, now);
		var token = jwtService.createAccessToken(manager, now);
		var id = "00000000-0000-0000-0000-000000000000";

		for (var route : java.util.List.of("forms", "periods", "categories", "calls")) {
			mvc.perform(get("/api/scholarships/" + route).header("Authorization", "Bearer " + token))
					.andExpect(status().isOk());
			mvc.perform(post("/api/scholarships/" + route).header("Authorization", "Bearer " + token)
					.contentType(MediaType.APPLICATION_JSON).content("{}"))
					.andExpect(status().isBadRequest());
			for (var role : Role.values()) {
				if (role == Role.ADMIN || role == Role.SCHOLARSHIP_MANAGER) continue;
				var otherToken = jwtService.createAccessToken(new User("other@sizz.test", "Other", "User", "hash", role, now), now);
				mvc.perform(get("/api/scholarships/" + route).header("Authorization", "Bearer " + otherToken))
						.andExpect(status().isForbidden());
			}
		}
		for (var route : java.util.List.of("categories/" + id, "calls/" + id + "/status",
				"admin/applications/" + id + "/files/" + id + "/review")) {
			mvc.perform(put("/api/scholarships/" + route).header("Authorization", "Bearer " + token)
					.contentType(MediaType.APPLICATION_JSON).content("{}"))
					.andExpect(status().isBadRequest());
		}
		for (var route : java.util.List.of("forms/" + id + "/versions", "calls/" + id + "/forms")) {
			mvc.perform(post("/api/scholarships/" + route).header("Authorization", "Bearer " + token)
					.contentType(MediaType.APPLICATION_JSON).content("{}"))
					.andExpect(status().isBadRequest());
		}
		mvc.perform(get("/api/scholarships/admin/calls/" + id + "/applications").header("Authorization", "Bearer " + token))
				.andExpect(status().isNotFound());
		mvc.perform(get("/api/admin/users").header("Authorization", "Bearer " + token)).andExpect(status().isForbidden());
		mvc.perform(put("/api/admin/users/" + id + "/role").header("Authorization", "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON).content("{\"role\":\"ADMIN\"}"))
				.andExpect(status().isForbidden());
		mvc.perform(post("/api/scholarships/calls/" + id + "/grants").header("Authorization", "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON).content("{}"))
				.andExpect(status().isForbidden());
		mvc.perform(get("/api/scholarships/admin/grants/" + id + "/months").header("Authorization", "Bearer " + token))
				.andExpect(status().isForbidden());
	}

	@Test
	void scholarshipManagerCanCreateReadAndVersionExamsIncludingAnswerKeys() throws Exception {
		var now = Instant.now();
		var manager = users.save(new User("exam-manager@sizz.test", "Manager", "Exam", "hash", Role.SCHOLARSHIP_MANAGER, now));
		var token = jwtService.createAccessToken(manager, now);
		var fields = """
				{"fields":[{"key":"question","label":"Pregunta","type":"YES_NO","required":true,
				"sortOrder":0,"correctAnswer":true,"scoreWeight":1}]}
				""";
		var created = mvc.perform(post("/api/scholarships/forms").header("Authorization", "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"name\":\"Examen del encargado\",\"purpose\":\"EXAM\"," + fields.substring(1)))
				.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
		var id = token(Pattern.compile("\\\"id\\\":\\\"([^\\\"]+)\\\""), created);
		mvc.perform(get("/api/scholarships/forms/" + id).header("Authorization", "Bearer " + token))
				.andExpect(status().isOk()).andExpect(content().string(org.hamcrest.Matchers.containsString("\"correctAnswer\":true")));
		mvc.perform(post("/api/scholarships/forms/" + id + "/versions").header("Authorization", "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON).content(fields))
				.andExpect(status().isCreated());
		var studentToken = jwtService.createAccessToken(new User("exam-reader@sizz.test", "Student", "User", "hash", Role.USER, now), now);
		mvc.perform(get("/api/scholarships/forms/" + id).header("Authorization", "Bearer " + studentToken))
				.andExpect(status().isForbidden());
	}

	@Test
	void k40InternalApiRequiresItsOwnSharedKey() throws Exception {
		mvc.perform(get("/api/internal/k40/pending-guides"))
				.andExpect(status().isUnauthorized());
		mvc.perform(get("/api/internal/k40/pending-guides").header("X-K40-Key", "wrong-key"))
				.andExpect(status().isUnauthorized());
		mvc.perform(get("/api/internal/k40/pending-guides").header("X-K40-Key", "test-k40-key"))
				.andExpect(status().isOk()).andExpect(content().json("[]"));
	}

	@Test
	void onlyAdminCanAssignUserRoles() throws Exception {
		var now = Instant.now();
		var target = users.save(new User("role-target@sizz.test", "Target", "User", "hash", Role.USER, now));
		var student = new User("role-student@sizz.test", "Student", "User", "hash", Role.USER, now);
		var studentToken = jwtService.createAccessToken(student, now);
		var body = "{\"role\":\"SCHOLARSHIP_MANAGER\"}";

		mvc.perform(put("/api/admin/users/{id}/role", target.getId()).header("Authorization", "Bearer " + studentToken)
				.contentType(MediaType.APPLICATION_JSON).content(body))
				.andExpect(status().isForbidden());
		assertThat(users.findById(target.getId()).orElseThrow().getRole()).isEqualTo(Role.USER);

		var admin = new User("role-admin@sizz.test", "Admin", "User", "hash", Role.ADMIN, now);
		var adminToken = jwtService.createAccessToken(admin, now);
		mvc.perform(put("/api/admin/users/{id}/role", target.getId()).header("Authorization", "Bearer " + adminToken)
				.contentType(MediaType.APPLICATION_JSON).content(body))
				.andExpect(status().isOk()).andExpect(content().json("{\"role\":\"SCHOLARSHIP_MANAGER\"}"));
		assertThat(users.findById(target.getId()).orElseThrow().getRole()).isEqualTo(Role.SCHOLARSHIP_MANAGER);
		mvc.perform(get("/api/admin/users").header("Authorization", "Bearer " + adminToken))
				.andExpect(status().isOk()).andExpect(content().string(org.hamcrest.Matchers.containsString("role-target@sizz.test")));
	}

	@Test
	void registerLoginRefreshAndPublicEndpoint() throws Exception {
		mvc.perform(get("/"))
				.andExpect(status().isOk())
				.andExpect(content().json("{\"message\":\"Bienvenido a SIZZ!\"}"));

		mvc.perform(get("/api"))
				.andExpect(status().isOk())
				.andExpect(content().json("""
						{
						  "message":"Bienvenido a SIZZ, por favor autentifíquese y envíe un servicio válido para empezar",
						  "version":"0.1"
						}
						"""));

		mvc.perform(get("/api/private"))
				.andExpect(status().isUnauthorized());

		mvc.perform(get("/private"))
				.andExpect(status().isUnauthorized())
				.andExpect(content().json("""
						{"code":"UNAUTHORIZED","message":"Inicia sesión para continuar.","details":[]}
						"""));

		mvc.perform(get("/").header("Authorization", "Bearer invalid"))
				.andExpect(status().isUnauthorized())
				.andExpect(content().json("""
						{"code":"UNAUTHORIZED","message":"Inicia sesión para continuar.","details":[]}
						"""));

		mvc.perform(post("/api/auth/register")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"firstName":"Test","lastName":"User","email":"user@sizz.test","password":"password123","code":"000000"}
						"""))
				.andExpect(status().isNoContent());

		// After register, the user exists but is inactive. The service generated a random code.
		// For testing, we insert a known verification code associated with the user.
		var user = users.findByEmail("user@sizz.test").orElseThrow();
		var codeHash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest("000000".getBytes(StandardCharsets.UTF_8)));
		verificationCodes.save(new VerificationCode(user, codeHash, Instant.now().plus(10, ChronoUnit.MINUTES)));

		// Verify account before login (new flow: register → verify → login)
		var verifyResponse = mvc.perform(post("/api/auth/verify")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"email":"user@sizz.test","code":"000000"}
						"""))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();

		var accessToken = token(ACCESS_TOKEN, verifyResponse);
		var refreshToken = token(REFRESH_TOKEN, verifyResponse);
		assertThat(java.util.Base64.getUrlDecoder().decode(refreshToken)).hasSize(32);
		assertThat(users.findByEmail("user@sizz.test").orElseThrow().getId().version()).isEqualTo(7);

		mvc.perform(get("/").header("Authorization", "Bearer " + accessToken))
				.andExpect(status().isOk())
				.andExpect(content().json("{\"message\":\"Bienvenido a SIZZ!\"}"));

		var refreshed = mvc.perform(post("/api/auth/refresh")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"refreshToken\":\"" + refreshToken + "\"}"))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();

		assertThat(token(REFRESH_TOKEN, refreshed)).isNotEqualTo(refreshToken);

		mvc.perform(post("/api/auth/refresh")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"refreshToken\":\"" + refreshToken + "\"}"))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void stageRoutesKeepPublicEventsAndAdminOnlyCatalogWrites() throws Exception {
		mvc.perform(get("/api/events"))
				.andExpect(status().isOk()).andExpect(content().json("[]"));
		mvc.perform(get("/api/catalog/activities"))
				.andExpect(status().isUnauthorized());

		var now = Instant.now();
		var student = new User("catalog-student@sizz.test", "Student", "User", "hash", Role.USER, now);
		var studentToken = jwtService.createAccessToken(student, now);
		var body = "{\"name\":\"Stage integration activity\",\"duration\":30,\"topic\":\"FISICA\"}";
		mvc.perform(get("/api/catalog/activities").header("Authorization", "Bearer " + studentToken))
				.andExpect(status().isOk());
		mvc.perform(post("/api/catalog/activities").header("Authorization", "Bearer " + studentToken)
				.contentType(MediaType.APPLICATION_JSON).content(body))
				.andExpect(status().isForbidden());

		var admin = new User("catalog-admin@sizz.test", "Admin", "User", "hash", Role.ADMIN, now);
		var adminToken = jwtService.createAccessToken(admin, now);
		mvc.perform(post("/api/catalog/activities").header("Authorization", "Bearer " + adminToken)
				.contentType(MediaType.APPLICATION_JSON).content(body))
				.andExpect(status().isCreated());
	}

	private String token(Pattern pattern, String response) {
		var matcher = pattern.matcher(response);
		assertThat(matcher.find()).isTrue();
		return matcher.group(1);
	}
}

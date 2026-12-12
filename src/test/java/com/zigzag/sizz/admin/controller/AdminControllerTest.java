package com.zigzag.sizz.admin.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.sql.DataSource;
import java.util.List;
import java.util.UUID;

import com.zigzag.sizz.admin.model.AppRole;
import com.zigzag.sizz.admin.model.AuditLog;
import com.zigzag.sizz.admin.model.SystemParameter;
import com.zigzag.sizz.admin.repository.AppRoleRepository;
import com.zigzag.sizz.admin.repository.AuditLogRepository;
import com.zigzag.sizz.admin.repository.SystemParameterRepository;
import com.zigzag.sizz.auth.service.JwtService;
import com.zigzag.sizz.user.model.Role;
import com.zigzag.sizz.user.model.User;
import com.zigzag.sizz.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:sizz_admin_test;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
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
class AdminControllerTest {

    @TempDir
    static Path documentStorage;

    @DynamicPropertySource
    static void documentStoragePaths(DynamicPropertyRegistry properties) {
        properties.add("sizz.storage.local-path.documents", () -> documentStorage.resolve("notices").toString());
        properties.add("sizz.storage.local-path.official-documents", () -> documentStorage.resolve("letters").toString());
    }

    @Autowired
    private MockMvc mvc;

    @Autowired
    private DataSource dataSource;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private AppRoleRepository appRoleRepository;

    @Autowired
    private SystemParameterRepository systemParameterRepository;

    @Autowired
    private AuditLogRepository auditLogRepository;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private User adminUser;
    private String adminToken;
    private User normalUser;
    private String userToken;

    @BeforeEach
    void setUp() {
        auditLogRepository.deleteAll();
        systemParameterRepository.deleteAll();
        appRoleRepository.deleteAll();
        userRepository.deleteAll();

        Instant now = Instant.now();
        adminUser = userRepository.save(new User("admin@test.com", "Admin", "Super", passwordEncoder.encode("Password123!"), Role.ADMIN, now));
        normalUser = userRepository.save(new User("user@test.com", "Normal", "User", passwordEncoder.encode("Password123!"), Role.USER, now));

        adminToken = jwtService.createAccessToken(adminUser, now);
        userToken = jwtService.createAccessToken(normalUser, now);
    }

    @Test
    void unauthenticatedRequestsAreUnauthorized() throws Exception {
        mvc.perform(get("/api/admin/users"))
                .andExpect(status().isUnauthorized());

        mvc.perform(get("/api/admin/roles"))
                .andExpect(status().isUnauthorized());

        mvc.perform(get("/api/admin/parameters"))
                .andExpect(status().isUnauthorized());

        mvc.perform(get("/api/admin/audit"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void nonAdminUsersCannotAccessAdminEndpoints() throws Exception {
        mvc.perform(get("/api/admin/users")
                .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());

        mvc.perform(get("/api/admin/roles")
                .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());

        mvc.perform(get("/api/admin/parameters")
                .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());

        mvc.perform(get("/api/admin/audit")
                .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminCanListUsers() throws Exception {
        mvc.perform(get("/api/admin/users")
                .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.totalElements").value(2));
    }

    @Test
    void adminCanCreateUser() throws Exception {
        String requestJson = """
                {
                    "email": "cashier@test.com",
                    "firstName": "Carlos",
                    "lastName": "Cajero",
                    "password": "SecurePassword123!",
                    "role": "CASHIER"
                }
                """;

        mvc.perform(post("/api/admin/users")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestJson))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("cashier@test.com"))
                .andExpect(jsonPath("$.firstName").value("Carlos"))
                .andExpect(jsonPath("$.lastName").value("Cajero"))
                .andExpect(jsonPath("$.role").value("CASHIER"));

        User savedUser = userRepository.findByEmail("cashier@test.com").orElseThrow();
        assertThat(savedUser.getRole()).isEqualTo(Role.CASHIER);
        assertThat(passwordEncoder.matches("SecurePassword123!", savedUser.getPasswordHash())).isTrue();
    }

    @Test
    void adminCreatesUserWithNormalizedEmailAndRejectsCaseInsensitiveDuplicates() throws Exception {
        String requestJson = """
                {
                    "email": "Ana@Example.COM",
                    "firstName": "Ana",
                    "lastName": "Test",
                    "password": "SecurePassword123!",
                    "role": "USER"
                }
                """;

        mvc.perform(post("/api/admin/users")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestJson))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("ana@example.com"));

        User savedUser = userRepository.findByEmail("ana@example.com").orElseThrow();
        assertThat(savedUser.getEmail()).isEqualTo("ana@example.com");

        // Intento de duplicado con distinta capitalización
        String duplicateRequestJson = """
                {
                    "email": "aNa@eXaMple.com",
                    "firstName": "Ana",
                    "lastName": "Duplicate",
                    "password": "SecurePassword123!",
                    "role": "USER"
                }
                """;

        mvc.perform(post("/api/admin/users")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(duplicateRequestJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
    }

    @Test
    void adminCannotCreateUserWithDuplicateEmail() throws Exception {
        String requestJson = """
                {
                    "email": "user@test.com",
                    "firstName": "Duplicate",
                    "lastName": "User",
                    "password": "SecurePassword123!",
                    "role": "USER"
                }
                """;

        mvc.perform(post("/api/admin/users")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
    }

    @Test
    void adminCanUpdateUserRole() throws Exception {
        String requestJson = """
                {
                    "role": "GUIDE"
                }
                """;

        mvc.perform(put("/api/admin/users/{id}/role", normalUser.getId())
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(normalUser.getId().toString()))
                .andExpect(jsonPath("$.role").value("GUIDE"));

        User updatedUser = userRepository.findById(normalUser.getId()).orElseThrow();
        assertThat(updatedUser.getRole()).isEqualTo(Role.GUIDE);
    }

    @Test
    void adminCanListAndGetRoles() throws Exception {
        appRoleRepository.save(new AppRole("USER", "Usuario", "Usuario regular", true));
        appRoleRepository.save(new AppRole("ADMIN", "Administrador", "Acceso total", true));
        appRoleRepository.save(new AppRole("INACTIVE_ROLE", "Inactivo", "Rol deshabilitado", false));

        mvc.perform(get("/api/admin/roles")
                .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].code").value("USER"))
                .andExpect(jsonPath("$[1].code").value("ADMIN"));

        mvc.perform(get("/api/admin/roles/ADMIN")
                .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("ADMIN"))
                .andExpect(jsonPath("$.name").value("Administrador"));

        mvc.perform(get("/api/admin/roles/UNKNOWN")
                .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
    }

    @Test
    void adminCanListGetAndUpdateSystemParameters() throws Exception {
        SystemParameter param = systemParameterRepository.save(
                new SystemParameter("folio_reservation_prefix", "RV", "Prefijo de reservaciones", adminUser, Instant.now())
        );

        mvc.perform(get("/api/admin/parameters")
                .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].paramKey").value("folio_reservation_prefix"))
                .andExpect(jsonPath("$[0].paramValue").value("RV"));

        mvc.perform(get("/api/admin/parameters/folio_reservation_prefix")
                .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paramKey").value("folio_reservation_prefix"))
                .andExpect(jsonPath("$.paramValue").value("RV"));

        String updateJson = """
                {
                    "paramValue": "RES"
                }
                """;

        mvc.perform(put("/api/admin/parameters/folio_reservation_prefix")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(updateJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paramKey").value("folio_reservation_prefix"))
                .andExpect(jsonPath("$.paramValue").value("RES"));

        SystemParameter updated = systemParameterRepository.findByParamKey("folio_reservation_prefix").orElseThrow();
        assertThat(updated.getParamValue()).isEqualTo("RES");
        assertThat(updated.getUpdatedBy().getEmail()).isEqualTo("admin@test.com");
    }

    @Test
    void museumCapacityOnlyAcceptsPositiveWholeNumbers() throws Exception {
        JdbcClient.create(dataSource).sql("""
                CREATE TABLE IF NOT EXISTS guide_ticket_access
                (visit_date date NOT NULL, visitors integer NOT NULL, exited_at timestamp)
                """).update();
        String key = "museum_max_capacity";
        systemParameterRepository.save(new SystemParameter(key, "", "Aforo máximo", adminUser, Instant.now()));

        for (String invalid : List.of("0", "-5", "2.5", "2e3", "2147483648")) {
            mvc.perform(put("/api/admin/parameters/" + key)
                    .header("Authorization", "Bearer " + adminToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"paramValue\":\"" + invalid + "\"}"))
                    .andExpect(status().isBadRequest());
        }
        assertThat(systemParameterRepository.findByParamKey(key).orElseThrow().getParamValue()).isEmpty();

        mvc.perform(put("/api/admin/parameters/" + key)
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"paramValue": " 120 "}
                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paramValue").value("120"));

        assertThat(systemParameterRepository.findByParamKey(key).orElseThrow().getParamValue()).isEqualTo("120");
    }

    @Test
    void portalContentIsPublicToReadAndAdminOnlyToPublish() throws Exception {
        var jdbc = JdbcClient.create(dataSource);
        jdbc.sql("ALTER TABLE system_parameter ALTER COLUMN id SET DEFAULT RANDOM_UUID()").update();
        jdbc.sql("ALTER TABLE system_parameter ALTER COLUMN updated_at SET DEFAULT CURRENT_TIMESTAMP").update();
        new ResourceDatabasePopulator(new ClassPathResource("db/migration/V35__add_museum_capacity_parameter.sql"))
                .execute(dataSource);
        assertThat(systemParameterRepository.findByParamKey("museum_max_capacity")).isPresent();
        String publicPath = "/api/portal/content/inicio";
        String adminPath = "/api/admin/content/inicio";
        String payload = """
                {"title":" Un nuevo encabezado ", "description":"Un texto para el portal."}
                """;

        mvc.perform(get(publicPath))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Tu visita a Zigzag empieza aquí."));
        mvc.perform(put(adminPath).header("Authorization", "Bearer " + userToken)
                .contentType(MediaType.APPLICATION_JSON).content(payload))
                .andExpect(status().isForbidden());
        mvc.perform(put(adminPath).header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"title":" ", "description":"Descripción"}
                        """))
                .andExpect(status().isBadRequest());
        mvc.perform(put(adminPath).header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON).content(payload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Un nuevo encabezado"));
        mvc.perform(get(publicPath))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Un nuevo encabezado"));
        mvc.perform(get("/api/portal/content/desconocida"))
                .andExpect(status().isNotFound());
    }

    @Test
    void documentsRequireAnAdministratorAndPrivacyNoticeOpensInline() throws Exception {
        new ResourceDatabasePopulator(new ClassPathResource("db/migration/V36__add_administrative_documents.sql"))
                .execute(dataSource);
        String notice = "/api/admin/documents/privacy-notice";
        String letters = "/api/admin/documents/official-letters";
        var pdf = new MockMultipartFile("file", "documento.pdf", "application/pdf", "%PDF-1.7\n%%EOF".getBytes());
        var fake = new MockMultipartFile("file", "falso.pdf", "application/pdf", "HTML".getBytes());

        mvc.perform(get("/api/portal/privacy-notice")).andExpect(status().isNoContent());
        mvc.perform(multipart(notice).file(pdf).header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());
        mvc.perform(multipart(notice).file(fake).header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isBadRequest());
        mvc.perform(multipart(notice).file(pdf).header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.version").isString());
        mvc.perform(get("/api/portal/privacy-notice/pdf"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "application/pdf"))
                .andExpect(header().string("Content-Disposition", "inline; filename=\"aviso-de-privacidad.pdf\""));

        mvc.perform(get(letters + "/availability").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.available").value(false));
        mvc.perform(multipart(letters).file(pdf).param("folio", " COZCYT/123 ")
                .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.folio").value("COZCYT/123"));
        mvc.perform(get(letters + "/availability").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.available").value(true));
        mvc.perform(multipart(letters).file(pdf).param("folio", "cozcyt/123")
                .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isConflict());

        try (var uploaded = Files.list(documentStorage.resolve("letters"))) {
            Path file = uploaded.findFirst().orElseThrow();
            assertThat(file.getFileName().toString()).matches("\\d{4}(?:-\\d{2}){4}-ADM-[0-9a-f]{12}-[0-9a-f]{8}\\.pdf");
            Files.delete(file);
        }
        mvc.perform(get(letters + "/availability").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.available").value(false));
        mvc.perform(multipart(letters).file(pdf).param("folio", "COZCYT/123")
                .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());
    }

    @Test
    void weeklyReportsArePrivateAndValidateThePeriod() throws Exception {
        String path = "/api/admin/reports/reservaciones/weekly";
        mvc.perform(get(path)).andExpect(status().isUnauthorized());
        mvc.perform(get(path).header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());
        mvc.perform(get(path).param("weeks", "9").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isBadRequest());
        mvc.perform(get(path).param("weeks", "8").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(8))
                .andExpect(jsonPath("$[7].value").value(0));
    }

    @Test
    void adminCanQueryAuditLogsWithFilters() throws Exception {
        Instant now = Instant.now();
        AuditLog log1 = auditLogRepository.save(
                new AuditLog(adminUser, "CREATE_USER", "user", normalUser.getId(), "{\"role\":\"USER\"}", "127.0.0.1", now)
        );
        AuditLog log2 = auditLogRepository.save(
                new AuditLog(normalUser, "CANCEL_SALE", "sale", UUID.randomUUID(), "{\"amount\":100}", "192.168.1.1", now.plusSeconds(10))
        );

        // Sin filtros: retorna todos
        mvc.perform(get("/api/admin/audit")
                .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content.length()").value(2));

        // Filtrar por entidad
        mvc.perform(get("/api/admin/audit?entity=sale")
                .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].action").value("CANCEL_SALE"))
                .andExpect(jsonPath("$.content[0].entity").value("sale"));

        // Filtrar por usuario
        mvc.perform(get("/api/admin/audit?userId=" + adminUser.getId())
                .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].action").value("CREATE_USER"))
                .andExpect(jsonPath("$.content[0].userId").value(adminUser.getId().toString()));
    }
}

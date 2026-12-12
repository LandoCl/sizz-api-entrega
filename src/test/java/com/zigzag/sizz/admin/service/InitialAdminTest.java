package com.zigzag.sizz.admin.service;

import com.zigzag.sizz.user.model.Role;
import com.zigzag.sizz.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:sizz_initial_admin;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "security.jwt.secret=only-for-the-initial-admin-test-not-for-production",
        "sizz.bootstrap-admin.enabled=true",
        "sizz.bootstrap-admin.email= Admin@Example.test ",
        "sizz.bootstrap-admin.password=initial-admin-test-password"
})
@AutoConfigureMockMvc
class InitialAdminTest {

    @Autowired private InitialAdmin initializer;
    @Autowired private UserRepository users;
    @Autowired private MockMvc mvc;

    @Test
    void provisionsAnActiveAdminWhoCanLogInAndKeepsTheSameAccountOnRestart() throws Exception {
        var admin = users.findByEmail("admin@example.test").orElseThrow();
        assertThat(admin.getRole()).isEqualTo(Role.ADMIN);
        assertThat(admin.isActive()).isTrue();
        assertThat(admin.getPasswordHash()).startsWith("{bcrypt}");

        mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"admin@example.test","password":"initial-admin-test-password"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty());

        initializer.run(new DefaultApplicationArguments());
        var existing = users.findByEmail("admin@example.test").orElseThrow();
        assertThat(existing.getId()).isEqualTo(admin.getId());
        assertThat(existing.getPasswordHash()).isEqualTo(admin.getPasswordHash());
    }
}

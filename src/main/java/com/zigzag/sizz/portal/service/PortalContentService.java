package com.zigzag.sizz.portal.service;

import com.zigzag.sizz.portal.dto.PortalSectionContent;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;



@Service
public class PortalContentService {
    private final JdbcClient jdbc;

    public PortalContentService(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public PortalSectionContent get(String section) {
        var content = jdbc.sql("SELECT title, description FROM portal_section_content WHERE section_key = :section")
                .param("section", section)
                .query((row, number) -> new PortalSectionContent(row.getString("title"), row.getString("description")))
                .optional()
                .orElseThrow(PortalContentService::sectionNotFound);
        if (!"ayuda".equals(section)) return content;
        var questions = jdbc.sql("SELECT topic, position, question, answer FROM portal_help_question ORDER BY topic, position")
                .query(PortalSectionContent.Question.class).list();
        return new PortalSectionContent(content.title(), content.description(), questions);
    }

    @Transactional
    public PortalSectionContent update(String section, PortalSectionContent request) {
        var content = new PortalSectionContent(request.title().strip(), request.description().strip());
        int updated = jdbc.sql("""
                UPDATE portal_section_content SET title = :title, description = :description
                WHERE section_key = :section
                """)
                .param("title", content.title())
                .param("description", content.description())
                .param("section", section)
                .update();
        if (updated == 0) throw sectionNotFound();
        if ("ayuda".equals(section) && request.questions() != null) {
            for (var question : request.questions()) {
                int matched = jdbc.sql("""
                        UPDATE portal_help_question SET question = :question, answer = :answer
                        WHERE topic = :topic AND position = :position
                        """).param("question", question.question().strip()).param("answer", question.answer().strip())
                        .param("topic", question.topic()).param("position", question.position()).update();
                if (matched != 1) throw new IllegalArgumentException("Pregunta de ayuda desconocida.");
            }
        }
        return get(section);
    }

    private static ResponseStatusException sectionNotFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "No se encontró la sección del portal.");
    }
}

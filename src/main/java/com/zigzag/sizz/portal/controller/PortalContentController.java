package com.zigzag.sizz.portal.controller;

import com.zigzag.sizz.portal.dto.PortalSectionContent;
import com.zigzag.sizz.portal.service.PortalContentService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class PortalContentController {
    private final PortalContentService content;

    public PortalContentController(PortalContentService content) {
        this.content = content;
    }

    @GetMapping("/api/portal/content/{section}")
    public PortalSectionContent get(@PathVariable String section) {
        return content.get(section);
    }

    @PutMapping("/api/admin/content/{section}")
    public PortalSectionContent update(@PathVariable String section, @Valid @RequestBody PortalSectionContent request) {
        return content.update(section, request);
    }
}

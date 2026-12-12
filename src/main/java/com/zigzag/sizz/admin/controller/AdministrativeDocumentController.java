package com.zigzag.sizz.admin.controller;

import com.zigzag.sizz.admin.service.AdministrativeDocumentService;
import com.zigzag.sizz.admin.service.AdministrativeDocumentService.Notice;
import com.zigzag.sizz.admin.service.AdministrativeDocumentService.OfficialLetter;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

import java.util.UUID;

@RestController
public class AdministrativeDocumentController {
    private final AdministrativeDocumentService documents;

    public AdministrativeDocumentController(AdministrativeDocumentService documents) {
        this.documents = documents;
    }

    @GetMapping("/api/portal/privacy-notice")
    public ResponseEntity<Notice> currentNotice() {
        return documents.currentNotice().map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @GetMapping("/api/portal/privacy-notice/pdf")
    public ResponseEntity<Resource> currentNoticePdf() {
        return noticePdf(documents.currentNotice().orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND, "Aún no se ha publicado el aviso de privacidad.")).version());
    }

    @GetMapping("/api/portal/privacy-notice/{version}/pdf")
    public ResponseEntity<Resource> noticePdf(@PathVariable UUID version) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline().filename("aviso-de-privacidad.pdf").build().toString())
                .header("X-Content-Type-Options", "nosniff")
                .body(documents.readNotice(version));
    }

    @PostMapping(value = "/api/admin/documents/privacy-notice", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Notice publishNotice(@RequestParam MultipartFile file, @AuthenticationPrincipal Jwt administrator) {
        return documents.publishNotice(file, UUID.fromString(administrator.getClaimAsString("uid")));
    }

    @GetMapping("/api/admin/documents/official-letters/availability")
    public LetterAvailability officialLetterAvailability() {
        return new LetterAvailability(documents.hasOfficialLetters());
    }

    @PostMapping(value = "/api/admin/documents/official-letters", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public OfficialLetter uploadLetter(@RequestParam String folio, @RequestParam MultipartFile file,
            @AuthenticationPrincipal Jwt administrator) {
        return documents.uploadLetter(folio, file, UUID.fromString(administrator.getClaimAsString("uid")));
    }

    public record LetterAvailability(boolean available) {}
}

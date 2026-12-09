package com.nexusauth.notes.controller;

import com.nexusauth.notes.dto.AttachmentResponse;
import com.nexusauth.notes.entity.Attachment;
import com.nexusauth.notes.service.AttachmentService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/notes/{noteId}/attachments")
@Tag(name = "Attachments")
@SecurityRequirement(name = "bearerAuth")
public class AttachmentController {
    private final AttachmentService service;
    public AttachmentController(AttachmentService service) { this.service = service; }

    private static String uid(Jwt jwt) { return jwt.getClaimAsString("uid"); }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('SCOPE_notes.write')")
    public AttachmentResponse upload(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID noteId,
                                     @RequestParam("file") MultipartFile file) {
        return service.upload(uid(jwt), noteId, file);
    }

    @GetMapping
    @PreAuthorize("hasAuthority('SCOPE_notes.read')")
    public List<AttachmentResponse> list(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID noteId) {
        return service.list(uid(jwt), noteId);
    }

    @GetMapping("/{attachmentId}")
    @PreAuthorize("hasAuthority('SCOPE_notes.read')")
    public ResponseEntity<InputStreamResource> download(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID noteId,
                                                        @PathVariable UUID attachmentId) {
        AttachmentService.Download d = service.download(uid(jwt), noteId, attachmentId);
        Attachment a = d.meta();
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(a.getContentType()))
                .contentLength(a.getSizeBytes())
                .cacheControl(CacheControl.noStore())                       // private data: never cache in shared proxies
                .header("X-Content-Type-Options", "nosniff")
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(a.getFileName(), StandardCharsets.UTF_8).build().toString())
                .body(new InputStreamResource(d.content()));
    }

    @DeleteMapping("/{attachmentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('SCOPE_notes.write')")
    public void delete(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID noteId, @PathVariable UUID attachmentId) {
        service.delete(uid(jwt), noteId, attachmentId);
    }
}

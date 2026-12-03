package com.nexusauth.notes.controller;

import com.nexusauth.notes.dto.NoteRequest;
import com.nexusauth.notes.dto.NoteResponse;
import com.nexusauth.notes.service.NoteService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/notes")
@SecurityRequirement(name = "bearerAuth")
public class NoteController {
    private final NoteService service;
    public NoteController(NoteService service) { this.service = service; }

    private static String uid(Jwt jwt) { return jwt.getClaimAsString("uid"); }

    @GetMapping
    @PreAuthorize("hasAuthority('SCOPE_notes.read')")
    public Page<NoteResponse> list(@AuthenticationPrincipal Jwt jwt,
                                   @PageableDefault(size = 20, sort = "updatedAt", direction = Sort.Direction.DESC) Pageable p) {
        return service.list(uid(jwt), p);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('SCOPE_notes.write')")
    public NoteResponse create(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody NoteRequest r) { return service.create(uid(jwt), r); }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('SCOPE_notes.read')")
    public NoteResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) { return service.get(uid(jwt), id); }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('SCOPE_notes.write')")
    public NoteResponse update(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id, @Valid @RequestBody NoteRequest r) { return service.update(uid(jwt), id, r); }

    @DeleteMapping("/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('SCOPE_notes.write')")
    public void delete(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) { service.delete(uid(jwt), id); }

    // Scope (what the APP may do) AND role (what the USER may do): both come from the one token
    @GetMapping("/admin/all")
    @PreAuthorize("hasRole('ADMIN') and hasAuthority('SCOPE_notes.read')")
    public Page<NoteResponse> all(@PageableDefault(size = 50) Pageable p) { return service.listAll(p); }
}

package com.nexusauth.notes.service;

import com.nexusauth.common.web.ResourceNotFoundException;
import com.nexusauth.notes.dto.NoteRequest;
import com.nexusauth.notes.dto.NoteResponse;
import com.nexusauth.notes.entity.Note;
import com.nexusauth.notes.repository.NoteRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class NoteService {
    private final NoteRepository repo;
    public NoteService(NoteRepository repo) { this.repo = repo; }

    @Transactional(readOnly = true)
    public Page<NoteResponse> list(String owner, Pageable p) { return repo.findByOwnerId(owner, p).map(NoteResponse::from); }

    @Transactional(readOnly = true)
    public Page<NoteResponse> listAll(Pageable p) { return repo.findAll(p).map(NoteResponse::from); }

    @Transactional
    public NoteResponse create(String owner, NoteRequest r) { return NoteResponse.from(repo.save(new Note(owner, r.title(), r.content()))); }

    @Transactional(readOnly = true)
    public NoteResponse get(String owner, UUID id) { return NoteResponse.from(find(owner, id)); }

    @Transactional
    public NoteResponse update(String owner, UUID id, NoteRequest r) { Note n = find(owner, id); n.update(r.title(), r.content()); return NoteResponse.from(n); }

    @Transactional
    public void delete(String owner, UUID id) { repo.delete(find(owner, id)); }

    // 404 (not 403) for other people's notes: don't reveal that the id exists
    private Note find(String owner, UUID id) {
        return repo.findByIdAndOwnerId(id, owner).orElseThrow(() -> new ResourceNotFoundException("Note not found"));
    }
}

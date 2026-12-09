package com.nexusauth.notes.service;

import com.nexusauth.common.web.ResourceNotFoundException;
import com.nexusauth.notes.dto.NoteRequest;
import com.nexusauth.notes.dto.NoteResponse;
import com.nexusauth.notes.entity.Note;
import com.nexusauth.notes.repository.NoteRepository;
import com.nexusauth.notes.repository.NoteSpecifications;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class NoteService {
    private static final int MAX_SEARCH_PAGE_SIZE = 50;
    private static final int MAX_QUERY_LENGTH = 100;

    private final NoteRepository repo;
    private final AttachmentService attachments;

    public NoteService(NoteRepository repo, AttachmentService attachments) {
        this.repo = repo;
        this.attachments = attachments;
    }

    @Transactional(readOnly = true)
    public Page<NoteResponse> list(String owner, Pageable p) { return repo.findByOwnerId(owner, p).map(NoteResponse::from); }

    @Transactional(readOnly = true)
    public Page<NoteResponse> listAll(Pageable p) { return repo.findAll(p).map(NoteResponse::from); }

    /** Owner-scoped search. Sort order is fixed (newest first) so callers cannot sort by arbitrary properties. */
    @Transactional(readOnly = true)
    public Page<NoteResponse> search(String owner, String q, String tag, int page, int size) {
        String text = q == null ? null : q.substring(0, Math.min(q.length(), MAX_QUERY_LENGTH));
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_SEARCH_PAGE_SIZE),
                Sort.by(Sort.Direction.DESC, "updatedAt"));
        Specification<Note> spec = Specification.where(NoteSpecifications.ownedBy(owner))
                .and(NoteSpecifications.textContains(text))
                .and(NoteSpecifications.hasTag(tag));
        return repo.findAll(spec, pageable).map(NoteResponse::from);
    }

    @Transactional
    public NoteResponse create(String owner, NoteRequest r) {
        return NoteResponse.from(repo.save(new Note(owner, r.title(), r.content(), r.tags())));
    }

    @Transactional(readOnly = true)
    public NoteResponse get(String owner, UUID id) { return NoteResponse.from(find(owner, id)); }

    @Transactional
    public NoteResponse update(String owner, UUID id, NoteRequest r) {
        Note n = find(owner, id);
        n.update(r.title(), r.content(), r.tags());
        return NoteResponse.from(n);
    }

    @Transactional
    public void delete(String owner, UUID id) {
        Note n = find(owner, id);
        List<String> keys = attachments.storageKeysFor(n.getId());   // rows cascade in the DB; objects need explicit cleanup
        repo.delete(n);
        attachments.deleteObjectsAfterCommit(keys);
    }

    // 404 (not 403) for other people's notes: don't reveal that the id exists
    private Note find(String owner, UUID id) {
        return repo.findByIdAndOwnerId(id, owner).orElseThrow(() -> new ResourceNotFoundException("Note not found"));
    }
}

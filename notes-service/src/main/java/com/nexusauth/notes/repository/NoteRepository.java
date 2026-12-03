package com.nexusauth.notes.repository;

import com.nexusauth.notes.entity.Note;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface NoteRepository extends JpaRepository<Note, UUID> {
    Page<Note> findByOwnerId(String ownerId, Pageable pageable);
    Optional<Note> findByIdAndOwnerId(UUID id, String ownerId);
}

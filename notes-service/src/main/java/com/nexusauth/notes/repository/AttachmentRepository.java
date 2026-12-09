package com.nexusauth.notes.repository;

import com.nexusauth.notes.entity.Attachment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AttachmentRepository extends JpaRepository<Attachment, UUID> {
    List<Attachment> findByNoteIdAndOwnerIdOrderByCreatedAtDesc(UUID noteId, String ownerId);
    Optional<Attachment> findByIdAndNoteIdAndOwnerId(UUID id, UUID noteId, String ownerId);
    List<Attachment> findByNoteId(UUID noteId);
    long countByNoteId(UUID noteId);
}

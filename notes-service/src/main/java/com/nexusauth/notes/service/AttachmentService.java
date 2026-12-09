package com.nexusauth.notes.service;

import com.nexusauth.common.web.ResourceNotFoundException;
import com.nexusauth.notes.dto.AttachmentResponse;
import com.nexusauth.notes.entity.Attachment;
import com.nexusauth.notes.exception.AttachmentRejectedException;
import com.nexusauth.notes.exception.StorageException;
import com.nexusauth.notes.repository.AttachmentRepository;
import com.nexusauth.notes.repository.NoteRepository;
import com.nexusauth.notes.storage.ObjectStorage;
import com.nexusauth.notes.storage.StorageProperties;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Bytes go to object storage, metadata goes to PostgreSQL. The two cannot share a transaction, so the order is chosen
 * so failures leave the least harm: upload = object first, then row (delete the object if the row fails);
 * delete = row first, then object (a leftover object is garbage, a leftover row would be a broken link).
 */
@Service
public class AttachmentService {
    private static final Logger log = LoggerFactory.getLogger(AttachmentService.class);

    public record Download(Attachment meta, InputStream content) {}

    private final NoteRepository notes;
    private final AttachmentRepository attachments;
    private final ObjectStorage storage;
    private final StorageProperties props;
    private final MeterRegistry metrics;

    public AttachmentService(NoteRepository notes, AttachmentRepository attachments, ObjectStorage storage,
                             StorageProperties props, MeterRegistry metrics) {
        this.notes = notes; this.attachments = attachments; this.storage = storage;
        this.props = props; this.metrics = metrics;
    }

    public AttachmentResponse upload(String owner, UUID noteId, MultipartFile file) {
        requireNote(owner, noteId);                       // 404 for notes that are not yours
        try {
            AttachmentResponse response = doUpload(owner, noteId, file);
            metrics.counter("notes.attachments.uploaded", "outcome", "success").increment();
            metrics.summary("notes.attachments.upload.bytes").record(response.sizeBytes());
            return response;
        } catch (AttachmentRejectedException e) {
            metrics.counter("notes.attachments.uploaded", "outcome", "rejected").increment();
            throw e;
        } catch (RuntimeException e) {
            metrics.counter("notes.attachments.uploaded", "outcome", "error").increment();
            throw e;
        }
    }

    private AttachmentResponse doUpload(String owner, UUID noteId, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new AttachmentRejectedException(HttpStatus.BAD_REQUEST, "File is empty");
        }
        String contentType = file.getContentType() == null ? "" : file.getContentType().toLowerCase(Locale.ROOT);
        if (!props.allowedContentTypes().contains(contentType)) {
            throw new AttachmentRejectedException(HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                    "Content type not allowed. Allowed: " + props.allowedContentTypes());
        }
        if (attachments.countByNoteId(noteId) >= props.maxAttachmentsPerNote()) {
            throw new AttachmentRejectedException(HttpStatus.CONFLICT,
                    "A note can have at most " + props.maxAttachmentsPerNote() + " attachments");
        }

        byte[] data;
        try {
            data = file.getBytes();                       // bounded by spring.servlet.multipart.max-file-size
        } catch (IOException e) {
            throw new StorageException("Could not read upload", e);
        }
        if (!signatureMatches(contentType, data)) {       // do not trust the client-declared type alone
            throw new AttachmentRejectedException(HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                    "File content does not match the declared content type");
        }

        String key = owner + "/" + noteId + "/" + UUID.randomUUID();
        storage.put(key, data, contentType);
        try {
            Attachment saved = attachments.save(new Attachment(noteId, owner, safeFileName(file.getOriginalFilename()),
                    contentType, data.length, sha256(data), key));
            return AttachmentResponse.from(saved);
        } catch (RuntimeException e) {
            deleteQuietly(key);                           // compensate: do not leave an orphan object behind
            throw e;
        }
    }

    public List<AttachmentResponse> list(String owner, UUID noteId) {
        requireNote(owner, noteId);
        return attachments.findByNoteIdAndOwnerIdOrderByCreatedAtDesc(noteId, owner)
                .stream().map(AttachmentResponse::from).toList();
    }

    /** Not transactional on purpose: the returned stream must outlive any DB transaction. Caller closes it. */
    public Download download(String owner, UUID noteId, UUID attachmentId) {
        Attachment a = find(owner, noteId, attachmentId);
        return new Download(a, storage.open(a.getStorageKey()));
    }

    public void delete(String owner, UUID noteId, UUID attachmentId) {
        Attachment a = find(owner, noteId, attachmentId);
        attachments.delete(a);
        deleteQuietly(a.getStorageKey());
    }

    /** Called by NoteService before a note is deleted (rows cascade in the database, objects do not). */
    public List<String> storageKeysFor(UUID noteId) {
        return attachments.findByNoteId(noteId).stream().map(Attachment::getStorageKey).toList();
    }

    /** Delete objects only after the surrounding transaction commits, so a rollback never loses files. */
    public void deleteObjectsAfterCommit(List<String> keys) {
        if (keys.isEmpty()) return;
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override public void afterCommit() { keys.forEach(AttachmentService.this::deleteQuietly); }
            });
        } else {
            keys.forEach(this::deleteQuietly);
        }
    }

    private Attachment find(String owner, UUID noteId, UUID id) {
        return attachments.findByIdAndNoteIdAndOwnerId(id, noteId, owner)
                .orElseThrow(() -> new ResourceNotFoundException("Attachment not found"));
    }

    private void requireNote(String owner, UUID noteId) {
        notes.findByIdAndOwnerId(noteId, owner).orElseThrow(() -> new ResourceNotFoundException("Note not found"));
    }

    private void deleteQuietly(String key) {
        try { storage.delete(key); }
        catch (RuntimeException e) { log.warn("Could not delete object {} (orphaned; needs cleanup)", key, e); }
    }

    private static String safeFileName(String original) {
        String name = StringUtils.cleanPath(original == null ? "file" : original);
        name = name.substring(name.lastIndexOf('/') + 1).replaceAll("[\\p{Cntrl}\\\\/:*?\"<>|]", "_").trim();
        if (name.isBlank()) name = "file";
        return name.length() > 255 ? name.substring(0, 255) : name;
    }

    private static boolean signatureMatches(String type, byte[] d) {
        return switch (type) {
            case "image/png" -> startsWith(d, 0x89, 'P', 'N', 'G');
            case "image/jpeg" -> startsWith(d, 0xFF, 0xD8, 0xFF);
            case "application/pdf" -> startsWith(d, '%', 'P', 'D', 'F');
            case "text/plain" -> noNulBytes(d);
            default -> false;                             // allow-list: unknown types are rejected
        };
    }

    private static boolean startsWith(byte[] d, int... signature) {
        if (d.length < signature.length) return false;
        for (int i = 0; i < signature.length; i++) if ((d[i] & 0xFF) != signature[i]) return false;
        return true;
    }

    private static boolean noNulBytes(byte[] d) {
        for (byte b : d) if (b == 0) return false;
        return true;
    }

    private static String sha256(byte[] data) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data));
        } catch (NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }
}

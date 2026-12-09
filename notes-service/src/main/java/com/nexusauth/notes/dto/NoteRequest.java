package com.nexusauth.notes.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.Set;

/** {@code tags} may be omitted on update to keep the existing tags; send an empty array to clear them. */
public record NoteRequest(
        @NotBlank @Size(max = 200) String title,
        @Size(max = 10000) String content,
        @Size(max = 10, message = "at most 10 tags")
        Set<@Pattern(regexp = "^[A-Za-z0-9][A-Za-z0-9-]{0,29}$",
                message = "tags are 1-30 characters: letters, digits and hyphens") String> tags) {}

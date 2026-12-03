package com.nexusauth.auth_server.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.BatchSize;

import java.time.Instant;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

@Entity
@Table(name = "users")   // "user" is a reserved word in PostgreSQL
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, unique = true)
    private String email;

    @Column
    private String password;    // null for Google-only accounts

    @Column(nullable = false)
    private boolean enabled = true;

    @Column(name = "email_verified", nullable = false)
    private boolean emailVerified;

    @Column(name = "google_sub", unique = true, length = 64)
    private String googleSub;

    @Column(name = "display_name")
    private String displayName;

    @Column(name = "picture_url", length = 512)
    private String pictureUrl;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(name = "user_roles",
            joinColumns = @JoinColumn(name = "user_id"),
            inverseJoinColumns = @JoinColumn(name = "role_id"))
    @BatchSize(size = 50)                          // avoids N+1 on paged admin listing
    private Set<Role> roles = new HashSet<>();

    protected User() {}   // required by JPA

    public User(String email, String passwordHash) {
        this.email = email;
        this.password = passwordHash;
    }

    public static User federated(String email, String googleSub) {
        User u = new User(email, null);
        u.googleSub = googleSub;
        u.emailVerified = true;
        return u;
    }

    // --- behaviour -----------------------------------------------------------
    public void addRole(Role role) { roles.add(role); }
    public void replaceRoles(Set<Role> newRoles) { roles.clear(); roles.addAll(newRoles); }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public void linkGoogle(String sub) { this.googleSub = sub; this.emailVerified = true; }
    public void discardLocalPassword() { this.password = null; }   // pre-hijack defence, see FederatedUserService
    public void updateProfile(String name, String picture) {
        if (name != null) this.displayName = name;
        if (picture != null) this.pictureUrl = picture;
    }

    // --- getters -------------------------------------------------------------
    public UUID getId() { return id; }
    public String getEmail() { return email; }
    public String getPassword() { return password; }
    public boolean isEnabled() { return enabled; }
    public boolean isEmailVerified() { return emailVerified; }
    public String getGoogleSub() { return googleSub; }
    public String getDisplayName() { return displayName; }
    public String getPictureUrl() { return pictureUrl; }
    public Instant getCreatedAt() { return createdAt; }
    public Set<Role> getRoles() { return roles; }
}

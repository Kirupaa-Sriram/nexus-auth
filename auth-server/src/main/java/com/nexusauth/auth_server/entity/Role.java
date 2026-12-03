package com.nexusauth.auth_server.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "roles")
public class Role {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, unique = true, length = 32)
    private RoleName name;

    protected Role() {}
    public Role(RoleName name) { this.name = name; }

    public Long getId() { return id; }
    public RoleName getName() { return name; }

    @Override
    public boolean equals(Object o) {
        return o instanceof Role r && name == r.name;
    }
    @Override
    public int hashCode() {
        return name.hashCode();
    }
}

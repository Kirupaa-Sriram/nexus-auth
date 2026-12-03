package com.nexusauth.auth_server.repository;

import com.nexusauth.auth_server.entity.Role;
import com.nexusauth.auth_server.entity.RoleName;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface RoleRepository extends JpaRepository<Role, Long> {
    Optional<Role> findByName(RoleName name);
}

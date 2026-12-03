package com.nexusauth.auth_server.config;

import com.nexusauth.auth_server.entity.RoleName;
import com.nexusauth.auth_server.entity.User;
import com.nexusauth.auth_server.repository.RoleRepository;
import com.nexusauth.auth_server.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;


@Component
@ConditionalOnExpression("!'${nexus.bootstrap.admin-email:}'.isEmpty()")
public class AdminBootstrap implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);

    private final UserRepository users;
    private final RoleRepository roles;
    private final PasswordEncoder encoder;

    @Value("${nexus.bootstrap.admin-email}")
    private String email;
    @Value("${nexus.bootstrap.admin-password}")
    private String password;

    public AdminBootstrap(UserRepository users, RoleRepository roles, PasswordEncoder encoder) {
        this.users = users; this.roles = roles; this.encoder = encoder;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (users.existsByEmail(email)) return;
        User admin = new User(email.toLowerCase(), encoder.encode(password));
        admin.addRole(roles.findByName(RoleName.ROLE_USER).orElseThrow());
        admin.addRole(roles.findByName(RoleName.ROLE_ADMIN).orElseThrow());
        users.save(admin);
        log.warn("Bootstrap admin {} created: change the password and unset nexus.bootstrap.*", email);
    }
}

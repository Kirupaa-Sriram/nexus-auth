package com.nexusauth.auth_server.security.federated;

import com.nexusauth.auth_server.audit.AuditService;
import com.nexusauth.auth_server.entity.RoleName;
import com.nexusauth.auth_server.entity.User;
import com.nexusauth.auth_server.repository.RoleRepository;
import com.nexusauth.auth_server.repository.UserRepository;
import jakarta.transaction.Transactional;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class FederatedUserService {
    public record LocalIdentity(String email, List<GrantedAuthority> authorities) {}

    private final UserRepository users;
    private final RoleRepository roles;
    private final AuditService audit;

    public FederatedUserService(UserRepository users, RoleRepository roles, AuditService audit) {
        this.users = users; this.roles = roles; this.audit = audit;
    }

    @Transactional
    public LocalIdentity linkOrCreate(OidcUser google) {
        String email = google.getEmail() == null ? null : google.getEmail().toLowerCase().trim();
        if (email == null || !Boolean.TRUE.equals(google.getEmailVerified())) {
            throw new FederatedLoginException("Google account has no verified email");
        }
        String sub = google.getSubject();

        User user = users.findByGoogleSub(sub).orElseGet(() -> linkOrRegister(email, sub));
        if (!user.isEnabled()) throw new FederatedLoginException("Account disabled");

        user.updateProfile(google.getFullName(), google.getPicture());
        List<GrantedAuthority> authorities = user.getRoles().stream()
                .<GrantedAuthority>map(r -> new SimpleGrantedAuthority(r.getName().name())).toList();
        return new LocalIdentity(user.getEmail(), authorities);
    }

    private User linkOrRegister(String email, String sub) {
        return users.findByEmail(email).map(existing -> {
            if (existing.getGoogleSub() != null) {
                throw new FederatedLoginException("Email already linked to another Google account");
            }
            if (!existing.isEmailVerified()) existing.discardLocalPassword();   // pre-hijacking defence
            existing.linkGoogle(sub);
            audit.record("GOOGLE_ACCOUNT_LINKED", email, null);
            return existing;
        }).orElseGet(() -> {
            User created = User.federated(email, sub);
            created.addRole(roles.findByName(RoleName.ROLE_USER).orElseThrow());
            audit.record("GOOGLE_ACCOUNT_CREATED", email, null);
            return users.save(created);
        });
    }
}

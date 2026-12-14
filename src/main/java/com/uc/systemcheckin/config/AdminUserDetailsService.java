package com.uc.systemcheckin.config;

import com.uc.systemcheckin.model.AdminUser;
import com.uc.systemcheckin.repository.AdminUserRepository;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.List;

/** Looks an admin up by email OR username (same as the old Login.jsx behaviour). */
@Service
public class AdminUserDetailsService implements UserDetailsService {

    private final AdminUserRepository admins;

    public AdminUserDetailsService(AdminUserRepository admins) {
        this.admins = admins;
    }

    @Override
    public UserDetails loadUserByUsername(String identifier) throws UsernameNotFoundException {
        String id = identifier == null ? "" : identifier.trim();
        AdminUser admin = admins.findByUsernameIgnoreCase(id)
                .or(() -> admins.findByEmailIgnoreCase(id))
                .orElseThrow(() -> new UsernameNotFoundException("រកមិនឃើញអ្នកគ្រប់គ្រង៖ " + id));

        String role = admin.getRole() == null || admin.getRole().isBlank() ? "ADMIN" : admin.getRole().toUpperCase();
        return new AdminPrincipal(
                admin.getUsername(),
                admin.getPassword(),
                admin.getEmail(),
                List.of(new SimpleGrantedAuthority("ROLE_" + role)));
    }
}

package com.uc.systemcheckin.config;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.User;

import java.util.Collection;

/** Logged-in admin, carrying the email so the UI can show it. */
public class AdminPrincipal extends User {

    private final String email;

    public AdminPrincipal(String username, String password, String email,
                          Collection<? extends GrantedAuthority> authorities) {
        super(username, password, authorities);
        this.email = email;
    }

    public String getEmail() {
        return email;
    }

    public String getLabel() {
        return (email != null && !email.isBlank()) ? email : getUsername();
    }
}

package com.uc.systemcheckin.api;

import com.uc.systemcheckin.config.AdminPrincipal;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * GET /api/auth/me — the frontend login page calls this with the typed credentials (HTTP Basic).
 * 200 = credentials are valid (returns who is signed in), 401 = wrong email/username or password.
 */
@RestController
@RequestMapping("/api/auth")
public class AuthApiController {

    @GetMapping("/me")
    public Map<String, Object> me(Authentication auth) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("username", auth.getName());
        if (auth.getPrincipal() instanceof AdminPrincipal p) {
            m.put("email", p.getEmail());
            m.put("label", p.getLabel());
        } else {
            m.put("email", null);
            m.put("label", auth.getName());
        }
        return m;
    }
}

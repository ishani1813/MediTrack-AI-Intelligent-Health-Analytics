package com.meditrack.web;

import com.meditrack.domain.User;
import com.meditrack.dto.AuthDtos.LoginRequest;
import com.meditrack.dto.AuthDtos.RegisterRequest;
import com.meditrack.dto.AuthDtos.TokenResponse;
import com.meditrack.error.ApiException;
import com.meditrack.repo.UserRepository;
import com.meditrack.security.JwtService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/auth")
public class AuthController {
    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final JwtService jwt;

    public AuthController(UserRepository users, PasswordEncoder encoder, JwtService jwt) {
        this.users = users;
        this.encoder = encoder;
        this.jwt = jwt;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public TokenResponse register(@Valid @RequestBody RegisterRequest req) {
        String role = req.role() == null ? "patient" : req.role();
        // DELIBERATE CHANGE vs the FastAPI version: it let anyone self-register as "admin".
        if ("admin".equals(role)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Admin accounts cannot be self-registered");
        }
        if (users.existsByEmail(req.email())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Email already registered");
        }
        User u = new User();
        u.setEmail(req.email());
        u.setFullName(req.fullName());
        u.setHashedPassword(encoder.encode(req.password()));
        u.setRole(role);
        users.saveAndFlush(u);
        return TokenResponse.of(jwt.createToken(u.getId(), u.getRole(), u.getEmail()),
                u.getId(), u.getRole(), u.getFullName());
    }

    @PostMapping("/login")
    public TokenResponse login(@Valid @RequestBody LoginRequest req) {
        User u = users.findByEmail(req.email())
                .filter(found -> encoder.matches(req.password(), found.getHashedPassword()))
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Invalid email or password"));
        if (!u.isActive()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Account is deactivated");
        }
        return TokenResponse.of(jwt.createToken(u.getId(), u.getRole(), u.getEmail()),
                u.getId(), u.getRole(), u.getFullName());
    }
}

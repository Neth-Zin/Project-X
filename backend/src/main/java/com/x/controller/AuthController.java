package com.x.controller;

import com.x.model.User;
import com.x.repository.UserRepository;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private static final Pattern GMAIL = Pattern.compile("^[a-z0-9._%+-]+@gmail\\.com$");

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public AuthController(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    private String checkPassword(String p) {
        if (p.length() < 8) return "Password must be at least 8 characters";
        if (p.getBytes(StandardCharsets.UTF_8).length > 72) return "Password is too long (72 characters at most)";
        if (!p.matches(".*[A-Za-z].*")) return "Password needs at least one letter";
        if (!p.matches(".*[0-9].*")) return "Password needs at least one number";
        return null;
    }

    // @handle comes from the Gmail name, e.g. john.doe@gmail.com -> john_doe
    private String makeHandle(String email) {
        String base = email.substring(0, email.indexOf('@')).replaceAll("[^a-z0-9_]", "_");
        if (base.length() > 20) base = base.substring(0, 20);
        if (base.length() < 3) base = base + "user";
        String handle = base;
        int n = 1;
        while (userRepository.existsByUsername(handle)) {
            handle = base + (++n);
        }
        return handle;
    }

    @PostMapping("/register")
    public ResponseEntity<?> register(@RequestBody Map<String, String> body) {
        String email = body.get("email") == null ? "" : body.get("email").trim().toLowerCase();
        String password = body.get("password") == null ? "" : body.get("password");
        String name = body.get("displayName") == null ? "" : body.get("displayName").trim();

        if (name.isEmpty() || name.length() > 50) {
            return ResponseEntity.badRequest().body("Name is required (50 characters at most)");
        }
        if (email.length() > 100 || !GMAIL.matcher(email).matches()) {
            return ResponseEntity.badRequest().body("Use a Gmail address that ends with @gmail.com");
        }
        String problem = checkPassword(password);
        if (problem != null) {
            return ResponseEntity.badRequest().body(problem);
        }
        if (userRepository.existsByEmail(email)) {
            return ResponseEntity.status(409).body("This Gmail address is already registered");
        }

        User user = new User();
        user.setEmail(email);
        user.setUsername(makeHandle(email));
        user.setDisplayName(name);
        user.setPasswordHash(passwordEncoder.encode(password));
        userRepository.save(user);

        return ResponseEntity.ok(Map.of("id", user.getId(), "username", user.getUsername()));
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody Map<String, String> body, HttpSession session) {
        String id = body.get("login") != null ? body.get("login") : body.get("username");
        String password = body.get("password");
        if (id == null || id.isBlank() || password == null) {
            return ResponseEntity.status(401).body("Wrong email or password");
        }
        id = id.trim();
        Optional<User> found = userRepository.findByEmail(id.toLowerCase());
        if (found.isEmpty()) {
            found = userRepository.findByUsername(id);   // older accounts log in with their username
        }
        if (found.isEmpty() || !passwordEncoder.matches(password, found.get().getPasswordHash())) {
            return ResponseEntity.status(401).body("Wrong email or password");
        }
        session.setAttribute("userId", found.get().getId());
        return ResponseEntity.ok(Map.of("id", found.get().getId(), "username", found.get().getUsername()));
    }

    @PostMapping("/logout")
    public ResponseEntity<?> logout(HttpSession session) {
        session.invalidate();
        return ResponseEntity.ok("Logged out");
    }

    @GetMapping("/me")
    public ResponseEntity<?> me(HttpSession session) {
        Long userId = (Long) session.getAttribute("userId");
        if (userId == null) {
            return ResponseEntity.status(401).body("Not logged in");
        }
        return userRepository.findById(userId)
                .<ResponseEntity<?>>map(u -> {
                    Map<String, Object> m = new HashMap<>();
                    m.put("id", u.getId());
                    m.put("username", u.getUsername());
                    m.put("name", u.shownName());
                    return ResponseEntity.ok(m);
                })
                .orElse(ResponseEntity.status(401).body("Not logged in"));
    }
}
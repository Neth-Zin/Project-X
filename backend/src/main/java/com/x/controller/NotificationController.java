package com.x.controller;

import com.x.repository.NotificationRepository;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationRepository repo;

    public NotificationController(NotificationRepository repo) {
        this.repo = repo;
    }

    @GetMapping
    public ResponseEntity<?> list(HttpSession session) {
        Long me = (Long) session.getAttribute("userId");
        if (me == null) {
            return ResponseEntity.status(401).body("Please log in first");
        }
        List<Map<String, Object>> out = repo.findTop50ByRecipientIdOrderByCreatedAtDesc(me).stream().map(n -> {
            Map<String, Object> m = new HashMap<>();
            m.put("id", n.getId());
            m.put("kind", n.getKind());
            m.put("actorUsername", n.getActor().getUsername());
            m.put("actorName", n.getActor().shownName());
            m.put("postId", n.getPost() == null ? null : n.getPost().getId());
            String c = n.getPost() == null ? null : n.getPost().getContent();
            m.put("snippet", c == null ? null : (c.length() > 80 ? c.substring(0, 80) + "…" : c));
            m.put("createdAt", n.getCreatedAt().toString());
            m.put("seen", n.isSeen());
            return m;
        }).toList();
        return ResponseEntity.ok(out);
    }

    @GetMapping("/unread-count")
    public Map<String, Object> unread(HttpSession session) {
        Long me = (Long) session.getAttribute("userId");
        return Map.of("count", me == null ? 0L : repo.countByRecipientIdAndSeenFalse(me));
    }

    @PostMapping("/read-all")
    @Transactional
    public ResponseEntity<?> readAll(HttpSession session) {
        Long me = (Long) session.getAttribute("userId");
        if (me == null) {
            return ResponseEntity.status(401).body("Please log in first");
        }
        repo.markAllSeen(me);
        return ResponseEntity.ok("OK");
    }
}
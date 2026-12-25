package com.x.controller;

import com.x.model.Message;
import com.x.model.User;
import com.x.repository.MessageRepository;
import com.x.repository.UserRepository;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api/messages")
public class MessageController {

    private final MessageRepository messageRepository;
    private final UserRepository userRepository;

    public MessageController(MessageRepository messageRepository, UserRepository userRepository) {
        this.messageRepository = messageRepository;
        this.userRepository = userRepository;
    }

    @GetMapping("/conversations")
    public ResponseEntity<?> conversations(HttpSession session) {
        Long me = (Long) session.getAttribute("userId");
        if (me == null) return ResponseEntity.status(401).body("Please log in first");

        Map<Long, Map<String, Object>> byUser = new LinkedHashMap<>();
        for (Message m : messageRepository.findAllInvolving(me)) {       // newest first
            boolean mine = m.getSender().getId().equals(me);
            User other = mine ? m.getRecipient() : m.getSender();
            Map<String, Object> c = byUser.get(other.getId());
            if (c == null) {
                c = new HashMap<>();
                c.put("username", other.getUsername());
                c.put("name", other.shownName());
                c.put("lastMessage", m.getContent());
                c.put("lastAt", m.getCreatedAt().toString());
                c.put("lastFromMe", mine);
                c.put("unread", 0L);
                byUser.put(other.getId(), c);
            }
            if (!mine && !m.isSeen()) {
                c.put("unread", (Long) c.get("unread") + 1);
            }
        }
        return ResponseEntity.ok(new ArrayList<>(byUser.values()));
    }

    @GetMapping("/with/{username}")
    @Transactional
    public ResponseEntity<?> with(@PathVariable String username, HttpSession session) {
        Long me = (Long) session.getAttribute("userId");
        if (me == null) return ResponseEntity.status(401).body("Please log in first");
        User other = userRepository.findByUsername(username).orElse(null);
        if (other == null) return ResponseEntity.status(404).body("User not found");

        messageRepository.markSeen(me, other.getId());
        List<Map<String, Object>> out = messageRepository.findConversation(me, other.getId()).stream()
                .map(m -> Map.<String, Object>of(
                        "id", m.getId(),
                        "content", m.getContent(),
                        "createdAt", m.getCreatedAt().toString(),
                        "mine", m.getSender().getId().equals(me)))
                .toList();
        return ResponseEntity.ok(out);
    }

    @PostMapping("/to/{username}")
    public ResponseEntity<?> send(@PathVariable String username, @RequestBody Map<String, String> body,
                                  HttpSession session) {
        Long me = (Long) session.getAttribute("userId");
        if (me == null) return ResponseEntity.status(401).body("Please log in first");
        String text = body.get("content") == null ? "" : body.get("content").trim();
        if (text.isEmpty() || text.length() > 1000) {
            return ResponseEntity.badRequest().body("Message must be 1 to 1000 characters");
        }
        User other = userRepository.findByUsername(username).orElse(null);
        if (other == null) return ResponseEntity.status(404).body("User not found");
        if (other.getId().equals(me)) return ResponseEntity.badRequest().body("You can't message yourself");

        Message m = new Message();
        m.setSender(userRepository.findById(me).orElseThrow());
        m.setRecipient(other);
        m.setContent(text);
        messageRepository.save(m);
        return ResponseEntity.ok("Sent");
    }

    @GetMapping("/unread-count")
    public Map<String, Object> unread(HttpSession session) {
        Long me = (Long) session.getAttribute("userId");
        return Map.of("count", me == null ? 0L : messageRepository.countByRecipientIdAndSeenFalse(me));
    }
}
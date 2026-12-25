package com.x.controller;

import com.x.model.Follow;
import com.x.model.User;
import com.x.repository.FollowRepository;
import com.x.repository.PostRepository;
import com.x.repository.UserRepository;
import com.x.service.NotificationService;
import jakarta.servlet.http.HttpSession;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserRepository userRepository;
    private final FollowRepository followRepository;
    private final PostRepository postRepository;
    private final NotificationService notifications;

    public UserController(UserRepository userRepository, FollowRepository followRepository,
                          PostRepository postRepository, NotificationService notifications) {
        this.userRepository = userRepository;
        this.followRepository = followRepository;
        this.postRepository = postRepository;
        this.notifications = notifications;
    }

    private Map<String, Object> userDto(User u, Long me) {
        Map<String, Object> m = new HashMap<>();
        m.put("id", u.getId());
        m.put("username", u.getUsername());
        m.put("name", u.shownName());
        m.put("followingByMe", me != null && followRepository.existsByFollowerIdAndFolloweeId(me, u.getId()));
        return m;
    }

    @GetMapping("/suggestions")
    public List<Map<String, Object>> suggestions(HttpSession session) {
        Long me = (Long) session.getAttribute("userId");
        return userRepository.findSuggestions(me == null ? -1L : me, PageRequest.of(0, 3)).stream()
                .map(u -> userDto(u, me)).toList();
    }

    @GetMapping("/search")
    public List<Map<String, Object>> search(@RequestParam String q, HttpSession session) {
        Long me = (Long) session.getAttribute("userId");
        String term = q.trim();
        if (term.isEmpty() || term.startsWith("#")) return List.of();
        return userRepository
                .findTop10ByUsernameContainingIgnoreCaseOrDisplayNameContainingIgnoreCase(term, term).stream()
                .map(u -> userDto(u, me)).toList();
    }

    @GetMapping("/{username}")
    public ResponseEntity<?> profile(@PathVariable String username, HttpSession session) {
        Long me = (Long) session.getAttribute("userId");
        User u = userRepository.findByUsername(username).orElse(null);
        if (u == null) {
            return ResponseEntity.status(404).body("User not found");
        }
        Map<String, Object> m = userDto(u, me);
        m.put("displayName", u.getDisplayName());
        m.put("bio", u.getBio());
        m.put("joined", u.getCreatedAt().toString());
        m.put("followers", followRepository.countByFolloweeId(u.getId()));
        m.put("following", followRepository.countByFollowerId(u.getId()));
        m.put("posts", postRepository.countByUserIdAndParentIsNull(u.getId()));
        m.put("avatarVer", u.getAvatarVer());
        m.put("coverVer", u.getCoverVer());
        return ResponseEntity.ok(m);
    }

    @PutMapping("/me")
    @Transactional
    public ResponseEntity<?> updateMe(@RequestBody Map<String, String> body, HttpSession session) {
        Long me = (Long) session.getAttribute("userId");
        if (me == null) {
            return ResponseEntity.status(401).body("Please log in first");
        }
        String name = body.get("displayName") == null ? "" : body.get("displayName").trim();
        String bio = body.get("bio") == null ? "" : body.get("bio").trim();
        if (name.length() > 50 || bio.length() > 160) {
            return ResponseEntity.badRequest().body("Name max 50 characters, bio max 160 characters");
        }
        User u = userRepository.findById(me).orElseThrow();
        u.setDisplayName(name.isEmpty() ? null : name);
        u.setBio(bio.isEmpty() ? null : bio);
        userRepository.save(u);
        return ResponseEntity.ok("Saved");
    }

    @PostMapping("/{id}/follow")
    @Transactional
    public ResponseEntity<?> toggleFollow(@PathVariable Long id, HttpSession session) {
        Long me = (Long) session.getAttribute("userId");
        if (me == null) {
            return ResponseEntity.status(401).body("Please log in first");
        }
        if (me.equals(id)) {
            return ResponseEntity.badRequest().body("You can't follow yourself");
        }
        User target = userRepository.findById(id).orElse(null);
        if (target == null) {
            return ResponseEntity.status(404).body("User not found");
        }
        User user = userRepository.findById(me).orElseThrow();
        boolean following;
        if (followRepository.existsByFollowerIdAndFolloweeId(me, id)) {
            followRepository.deleteByFollowerIdAndFolloweeId(me, id);
            notifications.removeFollow(id, me);
            following = false;
        } else {
            Follow f = new Follow();
            f.setFollower(user);
            f.setFollowee(target);
            followRepository.save(f);
            notifications.create(target, user, "FOLLOW", null);
            following = true;
        }
        return ResponseEntity.ok(Map.of("following", following));
    }

    
}
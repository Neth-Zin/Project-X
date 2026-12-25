package com.x.controller;

import com.x.model.User;
import com.x.model.UserImage;
import com.x.repository.UserImageRepository;
import com.x.repository.UserRepository;
import jakarta.servlet.http.HttpSession;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

@RestController
@RequestMapping("/api/users")
public class UserImageController {

    private static final Set<String> TYPES = Set.of("image/png", "image/jpeg", "image/webp", "image/gif");

    private final UserRepository userRepository;
    private final UserImageRepository imageRepository;

    public UserImageController(UserRepository userRepository, UserImageRepository imageRepository) {
        this.userRepository = userRepository;
        this.imageRepository = imageRepository;
    }

    // username -> photo version, so the page knows who has a profile photo
    @GetMapping("/avatars")
    public Map<String, Long> avatars() {
        Map<String, Long> out = new HashMap<>();
        for (User u : userRepository.findByAvatarVerIsNotNull()) {
            out.put(u.getUsername(), u.getAvatarVer());
        }
        return out;
    }

    @GetMapping("/{username}/image/{kind}")
    public ResponseEntity<Resource> image(@PathVariable String username, @PathVariable String kind) {
        return userRepository.findByUsername(username)
                .flatMap(u -> imageRepository.findByUserIdAndKind(u.getId(), kind))
                .map(img -> ResponseEntity.ok()
                        .contentType(MediaType.parseMediaType(img.getContentType()))
                        .cacheControl(CacheControl.maxAge(Duration.ofDays(365)))
                        .body((Resource) new ByteArrayResource(img.getData())))
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping(value = "/me/image/{kind}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Transactional
    public ResponseEntity<?> upload(@PathVariable String kind, @RequestParam("file") MultipartFile file,
                                    HttpSession session) throws IOException {
        Long me = (Long) session.getAttribute("userId");
        if (me == null) return ResponseEntity.status(401).body("Please log in first");
        if (!kind.equals("avatar") && !kind.equals("cover")) {
            return ResponseEntity.status(404).body("Unknown image type");
        }
        if (file.isEmpty()) return ResponseEntity.badRequest().body("Choose an image first");
        String type = file.getContentType();
        if (type == null || !TYPES.contains(type)) {
            return ResponseEntity.badRequest().body("Use a PNG, JPG, WEBP or GIF image");
        }
        long max = kind.equals("avatar") ? 2L * 1024 * 1024 : 5L * 1024 * 1024;
        if (file.getSize() > max) {
            return ResponseEntity.badRequest()
                    .body(kind.equals("avatar") ? "Profile photo must be 2 MB or smaller" : "Cover must be 5 MB or smaller");
        }

        User u = userRepository.findById(me).orElseThrow();
        UserImage img = imageRepository.findByUserIdAndKind(me, kind).orElseGet(UserImage::new);
        img.setUser(u);
        img.setKind(kind);
        img.setContentType(type);
        img.setData(file.getBytes());
        imageRepository.save(img);

        long ver = System.currentTimeMillis();
        if (kind.equals("avatar")) u.setAvatarVer(ver); else u.setCoverVer(ver);
        userRepository.save(u);
        return ResponseEntity.ok(Map.of("version", ver));
    }

    @DeleteMapping("/me/image/{kind}")
    @Transactional
    public ResponseEntity<?> remove(@PathVariable String kind, HttpSession session) {
        Long me = (Long) session.getAttribute("userId");
        if (me == null) return ResponseEntity.status(401).body("Please log in first");
        if (!kind.equals("avatar") && !kind.equals("cover")) {
            return ResponseEntity.status(404).body("Unknown image type");
        }
        imageRepository.deleteByUserIdAndKind(me, kind);
        User u = userRepository.findById(me).orElseThrow();
        if (kind.equals("avatar")) u.setAvatarVer(null); else u.setCoverVer(null);
        userRepository.save(u);
        return ResponseEntity.ok("Removed");
    }
}
package com.x.controller;

import com.x.model.*;
import com.x.repository.*;
import com.x.service.NotificationService;
import jakarta.servlet.http.HttpSession;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@RestController
@RequestMapping("/api/posts")
public class PostController {

    private static final Set<String> MEDIA_TYPES = Set.of(
            "image/png", "image/jpeg", "image/gif", "image/webp",
            "video/mp4", "video/webm", "video/quicktime");
    private static final long MAX_IMAGE = 5L * 1024 * 1024;
    private static final long MAX_VIDEO = 30L * 1024 * 1024;
    private static final Pattern HASHTAG = Pattern.compile("#[\\p{L}\\p{M}\\p{N}_]+");

    private final PostRepository postRepository;
    private final UserRepository userRepository;
    private final PostLikeRepository likeRepository;
    private final RepostRepository repostRepository;
    private final BookmarkRepository bookmarkRepository;
    private final PostImageRepository imageRepository;
    private final NotificationRepository notificationRepository;
    private final NotificationService notifications;

    public PostController(PostRepository postRepository, UserRepository userRepository,
                          PostLikeRepository likeRepository, RepostRepository repostRepository,
                          BookmarkRepository bookmarkRepository, PostImageRepository imageRepository,
                          NotificationRepository notificationRepository, NotificationService notifications) {
        this.postRepository = postRepository;
        this.userRepository = userRepository;
        this.likeRepository = likeRepository;
        this.repostRepository = repostRepository;
        this.bookmarkRepository = bookmarkRepository;
        this.imageRepository = imageRepository;
        this.notificationRepository = notificationRepository;
        this.notifications = notifications;
    }

    private Long me(HttpSession s) {
        return (Long) s.getAttribute("userId");
    }

    private Map<String, Object> toDto(Post p, Long me) {
        Long id = p.getId();
        User u = p.getUser();
        Map<String, Object> m = new HashMap<>();
        m.put("id", id);
        m.put("userId", u.getId());
        m.put("username", u.getUsername());
        m.put("name", u.shownName());
        m.put("content", p.getContent());
        m.put("createdAt", p.getCreatedAt().toString());
        m.put("parentId", p.getParent() == null ? null : p.getParent().getId());
        m.put("parentUsername", p.getParent() == null ? null : p.getParent().getUser().getUsername());
        String ct = imageRepository.findContentTypeByPostId(id).orElse(null);
        m.put("mediaType", ct == null ? null : (ct.startsWith("video/") ? "video" : "image"));
        m.put("likeCount", likeRepository.countByPostId(id));
        m.put("likedByMe", me != null && likeRepository.existsByUserIdAndPostId(me, id));
        m.put("replyCount", postRepository.countByParentId(id));
        m.put("repostCount", repostRepository.countByPostId(id));
        m.put("repostedByMe", me != null && repostRepository.existsByUserIdAndPostId(me, id));
        m.put("bookmarkedByMe", me != null && bookmarkRepository.existsByUserIdAndPostId(me, id));
        return m;
    }

    // feed = all | following | user | replies | media | likes | bookmarks | search | popular
    @GetMapping
    public List<Map<String, Object>> timeline(@RequestParam(defaultValue = "all") String feed,
                                              @RequestParam(required = false) String username,
                                              @RequestParam(required = false) String q,
                                              HttpSession session) {
        Long me = me(session);
        Long uid = username == null ? null : userRepository.findByUsername(username).map(User::getId).orElse(null);
        List<Post> posts = switch (feed) {
            case "following" -> me == null ? List.<Post>of() : postRepository.findFollowingFeed(me);
            case "user" -> uid == null ? List.<Post>of() : postRepository.findByUserIdAndParentIsNullOrderByCreatedAtDesc(uid);
            case "replies" -> uid == null ? List.<Post>of() : postRepository.findByUserIdAndParentIsNotNullOrderByCreatedAtDesc(uid);
            case "likes" -> uid == null ? List.<Post>of() : likeRepository.findLikedPosts(uid);
            case "bookmarks" -> me == null ? List.<Post>of() : bookmarkRepository.findBookmarkedPosts(me);
            case "search" -> (q == null || q.isBlank()) ? List.<Post>of()
                    : postRepository.findTop50ByContentContainingIgnoreCaseAndParentIsNullOrderByCreatedAtDesc(q.trim());
            case "media" -> uid == null ? List.<Post>of() : postRepository.findMediaPosts(uid);
            case "popular" -> postRepository.findTop200ByParentIsNullOrderByCreatedAtDesc().stream()
                    .sorted((a, b) -> Long.compare(likeRepository.countByPostId(b.getId()),
                                                   likeRepository.countByPostId(a.getId())))
                    .toList();
            default -> postRepository.findByParentIsNullOrderByCreatedAtDesc();
        };
        return posts.stream().limit(100).map(p -> toDto(p, me)).toList();
    }

    @GetMapping("/trending")
    public List<Map<String, Object>> trending(@RequestParam(defaultValue = "5") int limit) {
        Map<String, Integer> counts = new HashMap<>();
        for (Post p : postRepository.findTop200ByParentIsNullOrderByCreatedAtDesc()) {
            Set<String> seen = new HashSet<>();
            Matcher mt = HASHTAG.matcher(p.getContent());
            while (mt.find()) {
                String tag = mt.group().toLowerCase();
                if (seen.add(tag)) counts.merge(tag, 1, Integer::sum);
            }
        }
        return counts.entrySet().stream()
                .sorted((a, b) -> b.getValue() - a.getValue())
                .limit(Math.min(Math.max(limit, 1), 20))
                .map(e -> Map.<String, Object>of("tag", e.getKey(), "count", e.getValue()))
                .toList();
    }

    @GetMapping("/{id}")
    public ResponseEntity<?> get(@PathVariable Long id, HttpSession session) {
        Long me = me(session);
        return postRepository.findById(id)
                .<ResponseEntity<?>>map(p -> ResponseEntity.ok(toDto(p, me)))
                .orElse(ResponseEntity.status(404).body("Post not found"));
    }

    @GetMapping("/{id}/replies")
    public List<Map<String, Object>> replies(@PathVariable Long id, HttpSession session) {
        Long me = me(session);
        return postRepository.findByParentIdOrderByCreatedAtAsc(id).stream().map(p -> toDto(p, me)).toList();
    }

    @GetMapping("/{id}/media")
    public ResponseEntity<Resource> media(@PathVariable Long id) {
        return imageRepository.findByPostId(id)
                .map(img -> ResponseEntity.ok()
                        .contentType(MediaType.parseMediaType(img.getContentType()))
                        .body((Resource) new ByteArrayResource(img.getData())))
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Transactional
    public ResponseEntity<?> create(@RequestParam("content") String content,
                                    @RequestParam(value = "image", required = false) MultipartFile image,
                                    @RequestParam(value = "parentId", required = false) Long parentId,
                                    HttpSession session) throws IOException {
        Long me = me(session);
        if (me == null) {
            return ResponseEntity.status(401).body("Please log in first");
        }
        String text = content == null ? "" : content.trim();
        if (text.isEmpty() || text.length() > 280) {
            return ResponseEntity.badRequest().body("Post must be 1 to 280 characters");
        }
        Post parent = null;
        if (parentId != null) {
            parent = postRepository.findById(parentId).orElse(null);
            if (parent == null) {
                return ResponseEntity.status(404).body("Post not found");
            }
        }
        boolean hasImage = image != null && !image.isEmpty();
        if (hasImage) {
            String type = image.getContentType();
            if (type == null || !MEDIA_TYPES.contains(type)) {
                return ResponseEntity.badRequest().body("Allowed: PNG, JPG, GIF, WEBP images or MP4, WEBM, MOV videos");
            }
            long limit = type.startsWith("video/") ? MAX_VIDEO : MAX_IMAGE;
            if (image.getSize() > limit) {
                return ResponseEntity.badRequest().body("Images up to 5 MB, videos up to 30 MB");
            }
        }
        User user = userRepository.findById(me).orElseThrow();
        Post post = new Post();
        post.setUser(user);
        post.setContent(text);
        post.setParent(parent);
        postRepository.save(post);

        if (hasImage) {
            PostImage pi = new PostImage();
            pi.setPost(post);
            pi.setContentType(image.getContentType());
            pi.setData(image.getBytes());
            imageRepository.save(pi);
        }
        if (parent != null) {
            notifications.create(parent.getUser(), user, "REPLY", post);
        }
        return ResponseEntity.ok(Map.of("id", post.getId()));
    }

    @PostMapping("/{id}/like")
    @Transactional
    public ResponseEntity<?> toggleLike(@PathVariable Long id, HttpSession session) {
        Long me = me(session);
        if (me == null) return ResponseEntity.status(401).body("Please log in first");
        Post post = postRepository.findById(id).orElse(null);
        if (post == null) return ResponseEntity.status(404).body("Post not found");
        User user = userRepository.findById(me).orElseThrow();
        if (likeRepository.existsByUserIdAndPostId(me, id)) {
            likeRepository.deleteByUserIdAndPostId(me, id);
            notifications.removeForPost(me, "LIKE", id);
        } else {
            PostLike l = new PostLike();
            l.setUser(user);
            l.setPost(post);
            likeRepository.save(l);
            notifications.create(post.getUser(), user, "LIKE", post);
        }
        return ResponseEntity.ok("OK");
    }

    @PostMapping("/{id}/repost")
    @Transactional
    public ResponseEntity<?> toggleRepost(@PathVariable Long id, HttpSession session) {
        Long me = me(session);
        if (me == null) return ResponseEntity.status(401).body("Please log in first");
        Post post = postRepository.findById(id).orElse(null);
        if (post == null) return ResponseEntity.status(404).body("Post not found");
        User user = userRepository.findById(me).orElseThrow();
        if (repostRepository.existsByUserIdAndPostId(me, id)) {
            repostRepository.deleteByUserIdAndPostId(me, id);
            notifications.removeForPost(me, "REPOST", id);
        } else {
            Repost r = new Repost();
            r.setUser(user);
            r.setPost(post);
            repostRepository.save(r);
            notifications.create(post.getUser(), user, "REPOST", post);
        }
        return ResponseEntity.ok("OK");
    }

    @PostMapping("/{id}/bookmark")
    @Transactional
    public ResponseEntity<?> toggleBookmark(@PathVariable Long id, HttpSession session) {
        Long me = me(session);
        if (me == null) return ResponseEntity.status(401).body("Please log in first");
        Post post = postRepository.findById(id).orElse(null);
        if (post == null) return ResponseEntity.status(404).body("Post not found");
        if (bookmarkRepository.existsByUserIdAndPostId(me, id)) {
            bookmarkRepository.deleteByUserIdAndPostId(me, id);
        } else {
            Bookmark b = new Bookmark();
            b.setUser(userRepository.findById(me).orElseThrow());
            b.setPost(post);
            bookmarkRepository.save(b);
        }
        return ResponseEntity.ok("OK");
    }

    @DeleteMapping("/{id}")
    @Transactional
    public ResponseEntity<?> delete(@PathVariable Long id, HttpSession session) {
        Long me = me(session);
        if (me == null) return ResponseEntity.status(401).body("Please log in first");
        Post post = postRepository.findById(id).orElse(null);
        if (post == null) return ResponseEntity.status(404).body("Post not found");
        if (!post.getUser().getId().equals(me)) {
            return ResponseEntity.status(403).body("You can only delete your own posts");
        }
        deleteTree(post);
        return ResponseEntity.ok("Deleted");
    }

    // delete replies first, then everything that points at the post, then the post itself
    private void deleteTree(Post post) {
        for (Post reply : postRepository.findByParentIdOrderByCreatedAtAsc(post.getId())) {
            deleteTree(reply);
        }
        Long id = post.getId();
        likeRepository.deleteByPostId(id);
        repostRepository.deleteByPostId(id);
        bookmarkRepository.deleteByPostId(id);
        imageRepository.deleteByPostId(id);
        notificationRepository.deleteByPostId(id);
        postRepository.delete(post);
        postRepository.flush();
    }
}
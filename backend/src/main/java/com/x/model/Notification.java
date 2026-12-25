package com.x.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "notifications")
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "recipient_id")
    private User recipient;

    @ManyToOne(optional = false)
    @JoinColumn(name = "actor_id")
    private User actor;

    @Column(nullable = false, length = 20)
    private String kind;          // LIKE, REPOST, REPLY, FOLLOW

    @ManyToOne
    @JoinColumn(name = "post_id")
    private Post post;

    private boolean seen = false;
    private LocalDateTime createdAt = LocalDateTime.now();

    public Long getId() { return id; }
    public User getRecipient() { return recipient; }
    public void setRecipient(User recipient) { this.recipient = recipient; }
    public User getActor() { return actor; }
    public void setActor(User actor) { this.actor = actor; }
    public String getKind() { return kind; }
    public void setKind(String kind) { this.kind = kind; }
    public Post getPost() { return post; }
    public void setPost(Post post) { this.post = post; }
    public boolean isSeen() { return seen; }
    public void setSeen(boolean seen) { this.seen = seen; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
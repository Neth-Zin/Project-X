package com.x.service;

import com.x.model.Notification;
import com.x.model.Post;
import com.x.model.User;
import com.x.repository.NotificationRepository;
import org.springframework.stereotype.Service;

@Service
public class NotificationService {

    private final NotificationRepository repo;

    public NotificationService(NotificationRepository repo) {
        this.repo = repo;
    }

    public void create(User recipient, User actor, String kind, Post post) {
        if (recipient.getId().equals(actor.getId())) return;
        boolean exists = post == null
                ? repo.existsByRecipientIdAndActorIdAndKind(recipient.getId(), actor.getId(), kind)
                : repo.existsByRecipientIdAndActorIdAndKindAndPostId(recipient.getId(), actor.getId(), kind, post.getId());
        if (exists) return;
        Notification n = new Notification();
        n.setRecipient(recipient);
        n.setActor(actor);
        n.setKind(kind);
        n.setPost(post);
        repo.save(n);
    }

    public void removeForPost(Long actorId, String kind, Long postId) {
        repo.deleteByActorIdAndKindAndPostId(actorId, kind, postId);
    }

    public void removeFollow(Long recipientId, Long actorId) {
        repo.deleteByRecipientIdAndActorIdAndKind(recipientId, actorId, "FOLLOW");
    }
}
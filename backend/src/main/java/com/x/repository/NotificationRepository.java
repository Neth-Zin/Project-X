package com.x.repository;

import com.x.model.Notification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface NotificationRepository extends JpaRepository<Notification, Long> {
    List<Notification> findTop50ByRecipientIdOrderByCreatedAtDesc(Long recipientId);
    long countByRecipientIdAndSeenFalse(Long recipientId);
    boolean existsByRecipientIdAndActorIdAndKind(Long recipientId, Long actorId, String kind);
    boolean existsByRecipientIdAndActorIdAndKindAndPostId(Long recipientId, Long actorId, String kind, Long postId);
    void deleteByRecipientIdAndActorIdAndKind(Long recipientId, Long actorId, String kind);
    void deleteByActorIdAndKindAndPostId(Long actorId, String kind, Long postId);
    void deleteByPostId(Long postId);

    @Modifying
    @Query("update Notification n set n.seen = true where n.recipient.id = :uid and n.seen = false")
    int markAllSeen(@Param("uid") Long uid);
}
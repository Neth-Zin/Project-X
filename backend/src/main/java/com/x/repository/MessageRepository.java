package com.x.repository;

import com.x.model.Message;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface MessageRepository extends JpaRepository<Message, Long> {

    @Query("select m from Message m where m.sender.id = :me or m.recipient.id = :me order by m.createdAt desc")
    List<Message> findAllInvolving(@Param("me") Long me);

    @Query("select m from Message m where (m.sender.id = :a and m.recipient.id = :b) " +
           "or (m.sender.id = :b and m.recipient.id = :a) order by m.createdAt asc")
    List<Message> findConversation(@Param("a") Long a, @Param("b") Long b);

    long countByRecipientIdAndSeenFalse(Long recipientId);

    @Modifying
    @Query("update Message m set m.seen = true where m.recipient.id = :me and m.sender.id = :other and m.seen = false")
    int markSeen(@Param("me") Long me, @Param("other") Long other);
}
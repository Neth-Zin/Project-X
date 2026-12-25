package com.x.repository;

import com.x.model.Bookmark;
import com.x.model.Post;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface BookmarkRepository extends JpaRepository<Bookmark, Long> {
    boolean existsByUserIdAndPostId(Long userId, Long postId);
    void deleteByUserIdAndPostId(Long userId, Long postId);
    void deleteByPostId(Long postId);

    @Query("select b.post from Bookmark b where b.user.id = :uid order by b.id desc")
    List<Post> findBookmarkedPosts(@Param("uid") Long uid);
}
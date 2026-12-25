package com.x.repository;

import com.x.model.Post;
import com.x.model.PostLike;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface PostLikeRepository extends JpaRepository<PostLike, Long> {
    boolean existsByUserIdAndPostId(Long userId, Long postId);
    long countByPostId(Long postId);
    void deleteByUserIdAndPostId(Long userId, Long postId);
    void deleteByPostId(Long postId);

    @Query("select l.post from PostLike l where l.user.id = :uid order by l.id desc")
    List<Post> findLikedPosts(@Param("uid") Long uid);
}
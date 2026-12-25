package com.x.repository;

import com.x.model.PostImage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface PostImageRepository extends JpaRepository<PostImage, Long> {
    Optional<PostImage> findByPostId(Long postId);
    boolean existsByPostId(Long postId);
    void deleteByPostId(Long postId);

    @Query("select i.contentType from PostImage i where i.post.id = :pid")
    Optional<String> findContentTypeByPostId(@Param("pid") Long pid);
}
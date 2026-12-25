package com.x.repository;

import com.x.model.Post;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface PostRepository extends JpaRepository<Post, Long> {
    List<Post> findByParentIsNullOrderByCreatedAtDesc();
    List<Post> findTop200ByParentIsNullOrderByCreatedAtDesc();
    List<Post> findByParentIdOrderByCreatedAtAsc(Long parentId);
    List<Post> findByUserIdAndParentIsNullOrderByCreatedAtDesc(Long userId);
    List<Post> findByUserIdAndParentIsNotNullOrderByCreatedAtDesc(Long userId);
    List<Post> findTop50ByContentContainingIgnoreCaseAndParentIsNullOrderByCreatedAtDesc(String q);
    long countByUserIdAndParentIsNull(Long userId);
    long countByParentId(Long parentId);

    @Query("select p from Post p where p.parent is null and p.user.id in " +
           "(select f.followee.id from Follow f where f.follower.id = :me) order by p.createdAt desc")
    List<Post> findFollowingFeed(@Param("me") Long me);

    @Query("select p from Post p where p.user.id = :uid and p.parent is null " +
       "and p.id in (select i.post.id from PostImage i) order by p.createdAt desc")
List<Post> findMediaPosts(@Param("uid") Long uid);
}
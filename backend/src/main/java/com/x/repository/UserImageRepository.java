package com.x.repository;

import com.x.model.UserImage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UserImageRepository extends JpaRepository<UserImage, Long> {
    Optional<UserImage> findByUserIdAndKind(Long userId, String kind);
    void deleteByUserIdAndKind(Long userId, String kind);
}
package com.x.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "users")
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true, nullable = false, length = 30)
    private String username;

    @Column(unique = true, length = 100)
    private String email;

    @Column(nullable = false)
    private String passwordHash;

    @Column(length = 50)
    private String displayName;

    @Column(length = 160)
    private String bio;

    private Long avatarVer;   // time of the last profile photo upload, null = no photo
    private Long coverVer;    // time of the last cover upload, null = no cover

    private LocalDateTime createdAt = LocalDateTime.now();

    public Long getId() { return id; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
    public String getDisplayName() { return displayName; }
    public void setDisplayName(String displayName) { this.displayName = displayName; }
    public String getBio() { return bio; }
    public void setBio(String bio) { this.bio = bio; }
    public Long getAvatarVer() { return avatarVer; }
    public void setAvatarVer(Long avatarVer) { this.avatarVer = avatarVer; }
    public Long getCoverVer() { return coverVer; }
    public void setCoverVer(Long coverVer) { this.coverVer = coverVer; }
    public LocalDateTime getCreatedAt() { return createdAt; }

    public String shownName() {
        return displayName == null || displayName.isBlank() ? username : displayName;
    }
}
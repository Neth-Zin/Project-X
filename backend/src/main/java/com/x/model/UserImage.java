package com.x.model;

import jakarta.persistence.*;

@Entity
@Table(name = "user_images", uniqueConstraints = @UniqueConstraint(columnNames = {"user_id", "kind"}))
public class UserImage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "user_id")
    private User user;

    @Column(nullable = false, length = 10)
    private String kind;           // avatar or cover

    @Column(nullable = false, length = 50)
    private String contentType;

    @Lob
    @Column(nullable = false)
    private byte[] data;

    public Long getId() { return id; }
    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }
    public String getKind() { return kind; }
    public void setKind(String kind) { this.kind = kind; }
    public String getContentType() { return contentType; }
    public void setContentType(String contentType) { this.contentType = contentType; }
    public byte[] getData() { return data; }
    public void setData(byte[] data) { this.data = data; }
}
package net.bouroumana.ordermanagement.user;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;

@Entity
@Getter
@Setter
@Table(name="users")
public class User {

    /** The protected admin created by migration V2 (BR-10): always id 1. */
    public static final long FOUNDER_ID = 1L;

    @Id
    @GeneratedValue(strategy= GenerationType.IDENTITY)
    private Long id;
    private String firstName;
    private String lastName;
    private String email;
    private String passwordHash; // it will be null while invited

    @Enumerated(EnumType.STRING)
    private Role role;

    @Enumerated(EnumType.STRING)
    private UserStatus status = UserStatus.INVITED;

    @CreationTimestamp
    private Instant createdAt;

    @UpdateTimestamp
    private Instant updatedAt;


    private Instant lastLoginAt;
    private Instant deletedAt;

    public boolean isDeleted(){
        return deletedAt != null;
    }

    public boolean isFounder() {
        return id != null && id == FOUNDER_ID;
    }



}

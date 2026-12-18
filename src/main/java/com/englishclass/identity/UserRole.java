package com.englishclass.identity;

import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.util.UUID;

@Entity
@Table(name = "user_roles")
public class UserRole {

    @EmbeddedId
    private Key id;

    public Key getId() { return id; }

    @Embeddable
    public static class Key implements Serializable {
        private UUID userId;
        private UUID roleId;

        public UUID getUserId() { return userId; }
        public UUID getRoleId() { return roleId; }
    }
}

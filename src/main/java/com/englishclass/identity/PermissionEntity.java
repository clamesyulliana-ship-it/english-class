package com.englishclass.identity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "permissions")
public class PermissionEntity {
    @Id
    private UUID id;
    private String code;
    private String description;

    public UUID getId() { return id; }
    public String getCode() { return code; }
    public String getDescription() { return description; }
}

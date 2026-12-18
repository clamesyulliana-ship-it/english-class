package com.englishclass.teaching;

import com.englishclass.shared.persistence.MutableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "teachers")
public class TeacherProfile extends MutableEntity {
    @Column(nullable = false, unique = true)
    private UUID userId;
    @Column(nullable = false)
    private String displayName;
    @Column(nullable = false)
    private String timezone;
    @Column(nullable = false)
    private boolean active;

    public UUID getUserId() { return userId; }
    public void setUserId(UUID userId) { this.userId = userId; }
    public String getDisplayName() { return displayName; }
    public void setDisplayName(String displayName) { this.displayName = displayName; }
    public String getTimezone() { return timezone; }
    public void setTimezone(String timezone) { this.timezone = timezone; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}

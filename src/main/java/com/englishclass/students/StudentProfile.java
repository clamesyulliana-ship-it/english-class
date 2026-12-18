package com.englishclass.students;

import com.englishclass.shared.persistence.MutableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "students")
public class StudentProfile extends MutableEntity {
    private UUID userId;
    @Column(nullable = false)
    private UUID createdByTeacherId;
    @Column(nullable = false)
    private String fullName;
    private String contactEmail;
    private String phone;
    @Column(nullable = false)
    private String timezone;
    @Column(nullable = false)
    private boolean active;

    public UUID getUserId() { return userId; }
    public void setUserId(UUID userId) { this.userId = userId; }
    public UUID getCreatedByTeacherId() { return createdByTeacherId; }
    public void setCreatedByTeacherId(UUID createdByTeacherId) { this.createdByTeacherId = createdByTeacherId; }
    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }
    public String getContactEmail() { return contactEmail; }
    public void setContactEmail(String contactEmail) { this.contactEmail = contactEmail; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
    public String getTimezone() { return timezone; }
    public void setTimezone(String timezone) { this.timezone = timezone; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}

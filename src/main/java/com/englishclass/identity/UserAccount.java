package com.englishclass.identity;

import com.englishclass.shared.persistence.MutableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

@Entity
@Table(name = "users")
public class UserAccount extends MutableEntity {

    @Column(nullable = false)
    private String normalizedEmail;
    private String passwordHash;
    @Column(nullable = false)
    private String displayName;
    @Column(nullable = false)
    private String timezone;
    @Column(nullable = false)
    private String status;
    @Column(nullable = false)
    private int securityVersion;

    public String getNormalizedEmail() { return normalizedEmail; }
    public void setNormalizedEmail(String normalizedEmail) { this.normalizedEmail = normalizedEmail; }
    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
    public String getDisplayName() { return displayName; }
    public void setDisplayName(String displayName) { this.displayName = displayName; }
    public String getTimezone() { return timezone; }
    public void setTimezone(String timezone) { this.timezone = timezone; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public int getSecurityVersion() { return securityVersion; }
    public void setSecurityVersion(int securityVersion) { this.securityVersion = securityVersion; }
}

package com.englishclass.teaching;

import com.englishclass.shared.persistence.MutableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "teaching_groups")
public class TeachingGroup extends MutableEntity {
    @Column(nullable = false)
    private UUID teacherId;
    @Column(nullable = false)
    private String name;
    @Column(nullable = false)
    private String modality;
    @Column(nullable = false)
    private int capacity;
    @Column(nullable = false)
    private String timezone;
    private String meetingUrl;
    private String sharedNotice;
    private String privateNotes;
    @Column(nullable = false)
    private boolean active;

    public UUID getTeacherId() { return teacherId; }
    public void setTeacherId(UUID teacherId) { this.teacherId = teacherId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getModality() { return modality; }
    public void setModality(String modality) { this.modality = modality; }
    public int getCapacity() { return capacity; }
    public void setCapacity(int capacity) { this.capacity = capacity; }
    public String getTimezone() { return timezone; }
    public void setTimezone(String timezone) { this.timezone = timezone; }
    public String getMeetingUrl() { return meetingUrl; }
    public void setMeetingUrl(String meetingUrl) { this.meetingUrl = meetingUrl; }
    public String getSharedNotice() { return sharedNotice; }
    public void setSharedNotice(String sharedNotice) { this.sharedNotice = sharedNotice; }
    public String getPrivateNotes() { return privateNotes; }
    public void setPrivateNotes(String privateNotes) { this.privateNotes = privateNotes; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}

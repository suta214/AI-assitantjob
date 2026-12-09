package com.jobagent.profile;

import com.jobagent.common.Json;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "profiles")
public class Profile {
    @Id
    private UUID id = UUID.randomUUID();
    private UUID userId;
    @Column(columnDefinition = "TEXT", nullable = false)
    private String data;
    private boolean savedOnce;
    private Instant updatedAt = Instant.now();

    protected Profile() {}

    public Profile(UUID userId, ProfileData data) {
        this.userId = userId;
        setData(data);
    }

    public UUID getUserId() { return userId; }
    public boolean isSavedOnce() { return savedOnce; }
    public void setSavedOnce(boolean savedOnce) { this.savedOnce = savedOnce; }
    public Instant getUpdatedAt() { return updatedAt; }

    public ProfileData getData() {
        return Json.read(data, ProfileData.class, ProfileData.empty()).normalized();
    }

    public void setData(ProfileData d) {
        this.updatedAt = Instant.now();
        this.data = Json.write(d.withUpdatedAt(updatedAt));
    }
}

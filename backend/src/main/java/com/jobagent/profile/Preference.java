package com.jobagent.profile;

import com.jobagent.common.Json;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "preferences")
public class Preference {
    @Id
    private UUID id = UUID.randomUUID();
    private UUID userId;
    @Column(columnDefinition = "TEXT", nullable = false)
    private String data;
    private Instant updatedAt = Instant.now();

    protected Preference() {}

    public Preference(UUID userId) {
        this.userId = userId;
        setData(PreferenceData.defaults());
    }

    public PreferenceData getData() {
        return Json.read(data, PreferenceData.class, PreferenceData.defaults()).normalized();
    }

    public void setData(PreferenceData d) {
        this.data = Json.write(d.normalized());
        this.updatedAt = Instant.now();
    }
}

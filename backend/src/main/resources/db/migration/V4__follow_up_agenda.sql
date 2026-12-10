-- S7 : suivi des candidatures (entretiens) et rappels deja envoyes (un seul rappel par evenement).
ALTER TABLE applications ADD COLUMN interview_at TIMESTAMP WITH TIME ZONE;
ALTER TABLE applications ADD COLUMN interview_note VARCHAR(500);
CREATE INDEX idx_applications_interview ON applications (interview_at);

CREATE TABLE reminders_sent (
    user_id      UUID         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    reminder_key VARCHAR(200) NOT NULL,
    created_at   TIMESTAMP WITH TIME ZONE NOT NULL,
    PRIMARY KEY (user_id, reminder_key)
);

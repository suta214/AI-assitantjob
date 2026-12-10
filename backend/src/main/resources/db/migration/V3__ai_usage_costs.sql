-- S4 : suivi des couts IA et des replis (migration additive, aucune donnee existante modifiee).
ALTER TABLE ai_usage ADD COLUMN provider VARCHAR(30);
ALTER TABLE ai_usage ADD COLUMN estimated_cost_usd NUMERIC(14, 6) NOT NULL DEFAULT 0;
ALTER TABLE ai_usage ADD COLUMN fallback_reason VARCHAR(200);
CREATE INDEX idx_ai_usage_created ON ai_usage (created_at);

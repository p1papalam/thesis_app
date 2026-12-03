-- Persist provenance per job: changing configuration must not relabel pending work.
ALTER TABLE thesis_analysis_jobs ADD COLUMN execution_mode TEXT NOT NULL DEFAULT 'EXTERNAL';
ALTER TABLE thesis_analysis_jobs ADD CONSTRAINT thesis_job_mode_ck CHECK (execution_mode IN ('MOCK','EXTERNAL'));
ALTER TABLE thesis_analysis_results ADD COLUMN producer TEXT NOT NULL DEFAULT 'LEGACY_UNKNOWN';
ALTER TABLE thesis_analysis_results ADD CONSTRAINT thesis_result_producer_ck CHECK (producer IN ('MOCK','EXTERNAL','LEGACY_UNKNOWN'));
ALTER TABLE thesis_inbox ADD COLUMN job_id UUID REFERENCES thesis_analysis_jobs(id);
ALTER TABLE thesis_alerts ADD COLUMN is_mock BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE thesis_incidents ADD COLUMN is_mock BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE thesis_outbox ADD COLUMN last_error TEXT;
ALTER TABLE thesis_outbox ADD CONSTRAINT thesis_outbox_attempts_ck CHECK (attempts >= 0);

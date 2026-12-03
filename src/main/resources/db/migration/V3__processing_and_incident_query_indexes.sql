CREATE INDEX thesis_outbox_claim_idx ON thesis_outbox(available_at, created_at) WHERE published_at IS NULL;
CREATE INDEX thesis_incidents_created_idx ON thesis_incidents(created_at DESC, id);
CREATE INDEX thesis_alerts_job_idx ON thesis_alerts(job_id);
CREATE INDEX thesis_incident_alerts_alert_idx ON thesis_incident_alerts(alert_id);
CREATE INDEX thesis_inbox_job_idx ON thesis_inbox(job_id);

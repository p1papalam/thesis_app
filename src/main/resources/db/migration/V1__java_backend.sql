CREATE TABLE thesis_event_batches (id UUID PRIMARY KEY, collector_id UUID NOT NULL, received_at TIMESTAMPTZ NOT NULL);
CREATE TABLE thesis_events (
 id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
 collector_id UUID NOT NULL, event_id UUID NOT NULL,
 batch_id UUID NOT NULL REFERENCES thesis_event_batches(id),
 occurred_at TIMESTAMPTZ NOT NULL, received_at TIMESTAMPTZ NOT NULL,
 host TEXT NOT NULL, source_type TEXT NOT NULL CHECK(source_type IN ('WINDOWS','LINUX','NETWORK')),
 event_type TEXT NOT NULL, payload JSONB NOT NULL, UNIQUE(collector_id,event_id)
);
CREATE INDEX thesis_events_batch_idx ON thesis_events(batch_id);
CREATE INDEX thesis_events_time_idx ON thesis_events(occurred_at);
CREATE INDEX thesis_events_host_time_idx ON thesis_events(host,occurred_at);
CREATE TABLE thesis_analysis_jobs (
 id UUID PRIMARY KEY, batch_id UUID NOT NULL REFERENCES thesis_event_batches(id),
 model_version TEXT NOT NULL, status TEXT NOT NULL CHECK(status IN ('QUEUED','RUNNING','COMPLETED','FAILED')),
 created_at TIMESTAMPTZ NOT NULL, completed_at TIMESTAMPTZ
);
CREATE TABLE thesis_outbox (
 id UUID PRIMARY KEY, routing_key TEXT NOT NULL, payload JSONB NOT NULL,
 created_at TIMESTAMPTZ NOT NULL, available_at TIMESTAMPTZ NOT NULL,
 attempts INTEGER NOT NULL DEFAULT 0, lease_until TIMESTAMPTZ, lease_owner UUID, published_at TIMESTAMPTZ
);
CREATE INDEX thesis_outbox_pending_idx ON thesis_outbox(available_at) WHERE published_at IS NULL;
CREATE TABLE thesis_inbox (message_id UUID PRIMARY KEY, received_at TIMESTAMPTZ NOT NULL);
CREATE TABLE thesis_analysis_results (
 job_id UUID PRIMARY KEY REFERENCES thesis_analysis_jobs(id),
 message_id UUID NOT NULL UNIQUE REFERENCES thesis_inbox(message_id), payload JSONB NOT NULL
);
CREATE TABLE thesis_alerts (
 id UUID PRIMARY KEY, job_id UUID NOT NULL REFERENCES thesis_analysis_jobs(id), finding_id UUID NOT NULL,
 severity TEXT NOT NULL CHECK(severity IN ('LOW','MEDIUM','HIGH','CRITICAL')),
 title TEXT NOT NULL, explanation JSONB NOT NULL, UNIQUE(job_id,finding_id)
);
CREATE TABLE thesis_alert_events (
 alert_id UUID NOT NULL REFERENCES thesis_alerts(id), event_id BIGINT NOT NULL REFERENCES thesis_events(id),
 PRIMARY KEY(alert_id,event_id)
);
CREATE TABLE thesis_incidents (
 id UUID PRIMARY KEY, title TEXT NOT NULL,
 status TEXT NOT NULL CHECK(status IN ('OPEN','INVESTIGATING','RESOLVED','FALSE_POSITIVE')),
 created_at TIMESTAMPTZ NOT NULL, version BIGINT NOT NULL DEFAULT 0
);
CREATE TABLE thesis_incident_alerts (
 incident_id UUID NOT NULL REFERENCES thesis_incidents(id), alert_id UUID NOT NULL REFERENCES thesis_alerts(id),
 PRIMARY KEY(incident_id,alert_id)
);
CREATE TABLE thesis_audit_events (
 id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY, actor TEXT NOT NULL, action TEXT NOT NULL,
 entity_id UUID, details JSONB NOT NULL, created_at TIMESTAMPTZ NOT NULL
);

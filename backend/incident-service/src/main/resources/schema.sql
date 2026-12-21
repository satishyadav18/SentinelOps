CREATE TABLE IF NOT EXISTS investigations (
    id uuid PRIMARY KEY,
    incident_id uuid NOT NULL REFERENCES incidents(id) ON DELETE CASCADE,
    created_at timestamptz NOT NULL DEFAULT now(),
    state varchar(16) NOT NULL,
    findings jsonb
)@@
CREATE INDEX IF NOT EXISTS investigations_by_incident ON investigations (incident_id, created_at DESC)@@
CREATE UNIQUE INDEX IF NOT EXISTS running_investigation ON investigations (incident_id) WHERE state = 'RUNNING'@@
CREATE TABLE IF NOT EXISTS investigation_outbox (
    id uuid PRIMARY KEY,
    incident_id uuid NOT NULL REFERENCES incidents(id) ON DELETE CASCADE,
    queued_at timestamptz NOT NULL DEFAULT now(),
    sent_at timestamptz
)@@
CREATE OR REPLACE FUNCTION sentinelops_queue_critical() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF NEW.severity = 'CRITICAL' THEN
        INSERT INTO investigation_outbox (id, incident_id) VALUES (gen_random_uuid(), NEW.id);
    END IF;
    RETURN NEW;
END;
$$@@
CREATE OR REPLACE TRIGGER sentinelops_queue_critical
AFTER INSERT ON incidents FOR EACH ROW EXECUTE FUNCTION sentinelops_queue_critical()@@

-- V1__create_initial_schema.sql
-- Initial schema for AI-Powered Autonomous Incident Resolution Platform
-- Uses UUID primary keys via gen_random_uuid() from pgcrypto

-- Enable pgcrypto for gen_random_uuid()
CREATE EXTENSION IF NOT EXISTS pgcrypto;

-- Roles
CREATE TABLE roles (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  name VARCHAR(100) NOT NULL UNIQUE,
  description TEXT,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  version INTEGER NOT NULL DEFAULT 0
);

-- Users
CREATE TABLE users (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  username VARCHAR(150) NOT NULL UNIQUE,
  email VARCHAR(254) NOT NULL UNIQUE,
  full_name VARCHAR(255),
  hashed_password TEXT,
  is_active BOOLEAN NOT NULL DEFAULT true,
  last_login TIMESTAMPTZ,
  metadata JSONB,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  version INTEGER NOT NULL DEFAULT 0
);

-- User roles join
CREATE TABLE user_roles (
  user_id UUID NOT NULL,
  role_id UUID NOT NULL,
  assigned_by UUID,
  assigned_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  PRIMARY KEY (user_id, role_id),
  CONSTRAINT fk_user_roles_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE RESTRICT,
  CONSTRAINT fk_user_roles_role FOREIGN KEY (role_id) REFERENCES roles(id) ON DELETE RESTRICT,
  CONSTRAINT fk_user_roles_assigned_by FOREIGN KEY (assigned_by) REFERENCES users(id) ON DELETE SET NULL
);

CREATE INDEX idx_user_roles_role_id ON user_roles(role_id);

-- Services
CREATE TABLE services (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  name VARCHAR(200) NOT NULL UNIQUE,
  description TEXT,
  owner_team VARCHAR(200),
  tags JSONB,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  version INTEGER NOT NULL DEFAULT 0
);

CREATE INDEX idx_services_tags ON services USING GIN (tags);

-- Alerts
CREATE TABLE alerts (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  external_id VARCHAR(500),
  source VARCHAR(100) NOT NULL,
  severity VARCHAR(50) NOT NULL,
  message TEXT,
  service_id UUID,
  environment VARCHAR(100),
  detected_at TIMESTAMPTZ NOT NULL,
  host VARCHAR(255),
  pod VARCHAR(255),
  cluster VARCHAR(255),
  metric_name VARCHAR(255),
  metric_value NUMERIC,
  raw_payload JSONB,
  dedup_key VARCHAR(500),
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  created_by UUID,
  version INTEGER NOT NULL DEFAULT 0,
  CONSTRAINT fk_alerts_service FOREIGN KEY (service_id) REFERENCES services(id) ON DELETE RESTRICT,
  CONSTRAINT fk_alerts_created_by FOREIGN KEY (created_by) REFERENCES users(id) ON DELETE SET NULL,
  CONSTRAINT chk_alerts_severity CHECK (severity IN ('INFO','WARNING','CRITICAL'))
);

-- External IDs are unique within each source when present
CREATE UNIQUE INDEX ux_alerts_source_external_id ON alerts(source, external_id) WHERE external_id IS NOT NULL;
CREATE INDEX idx_alerts_dedup_key ON alerts(dedup_key);
CREATE INDEX idx_alerts_detected_at ON alerts(detected_at);
CREATE INDEX idx_alerts_service_detected_at ON alerts(service_id, detected_at);
CREATE INDEX idx_alerts_raw_payload_gin ON alerts USING GIN (raw_payload);

-- Incidents
CREATE TABLE incidents (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  incident_number VARCHAR(50) NOT NULL UNIQUE,
  title VARCHAR(500) NOT NULL,
  description TEXT,
  severity VARCHAR(50) NOT NULL,
  status VARCHAR(50) NOT NULL,
  source VARCHAR(100),
  environment VARCHAR(100),
  affected_service_id UUID,
  detected_at TIMESTAMPTZ NOT NULL,
  resolved_at TIMESTAMPTZ,
  assigned_user_id UUID,
  assigned_team VARCHAR(200),
  correlation_key VARCHAR(500),
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  created_by UUID,
  version INTEGER NOT NULL DEFAULT 0,
  CONSTRAINT fk_incidents_service FOREIGN KEY (affected_service_id) REFERENCES services(id) ON DELETE RESTRICT,
  CONSTRAINT fk_incidents_assigned_user FOREIGN KEY (assigned_user_id) REFERENCES users(id) ON DELETE SET NULL,
  CONSTRAINT fk_incidents_created_by FOREIGN KEY (created_by) REFERENCES users(id) ON DELETE SET NULL,
  CONSTRAINT chk_incident_severity CHECK (severity IN ('LOW','MEDIUM','HIGH','CRITICAL')),
  CONSTRAINT chk_incident_status CHECK (status IN ('OPEN','INVESTIGATING','AI_ANALYZING','ROOT_CAUSE_IDENTIFIED','AWAITING_APPROVAL','REMEDIATING','VERIFYING','RESOLVED','FAILED','CLOSED'))
);

CREATE INDEX idx_incidents_correlation_key ON incidents(correlation_key);
CREATE INDEX idx_incidents_service ON incidents(affected_service_id);
CREATE INDEX idx_incidents_status ON incidents(status);
CREATE INDEX idx_incidents_severity ON incidents(severity);
CREATE INDEX idx_incidents_detected_at ON incidents(detected_at);

-- Incident <-> Alerts join
CREATE TABLE incident_alerts (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  incident_id UUID NOT NULL,
  alert_id UUID NOT NULL,
  relationship_type VARCHAR(50) NOT NULL DEFAULT 'related',
  added_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  note TEXT,
  CONSTRAINT fk_incident_alerts_incident FOREIGN KEY (incident_id) REFERENCES incidents(id) ON DELETE RESTRICT,
  CONSTRAINT fk_incident_alerts_alert FOREIGN KEY (alert_id) REFERENCES alerts(id) ON DELETE RESTRICT
);

CREATE UNIQUE INDEX ux_incident_alerts_pair ON incident_alerts(incident_id, alert_id);
CREATE INDEX idx_incident_alerts_alert_id ON incident_alerts(alert_id);

-- Incident timeline (append-only)
CREATE TABLE incident_timeline (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  incident_id UUID NOT NULL,
  entry_type VARCHAR(100) NOT NULL,
  actor_user_id UUID,
  payload JSONB,
  previous_state VARCHAR(100),
  new_state VARCHAR(100),
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  CONSTRAINT fk_timeline_incident FOREIGN KEY (incident_id) REFERENCES incidents(id) ON DELETE RESTRICT,
  CONSTRAINT fk_timeline_actor FOREIGN KEY (actor_user_id) REFERENCES users(id) ON DELETE SET NULL
);

CREATE INDEX idx_timeline_incident_created_at ON incident_timeline(incident_id, created_at);
CREATE INDEX idx_timeline_created_at ON incident_timeline(created_at);
CREATE INDEX idx_timeline_payload_gin ON incident_timeline USING GIN (payload);

-- Correlation rules
CREATE TABLE correlation_rules (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  name VARCHAR(255) NOT NULL,
  description TEXT,
  rule_json JSONB NOT NULL,
  is_active BOOLEAN NOT NULL DEFAULT true,
  created_by UUID,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  CONSTRAINT fk_corr_created_by FOREIGN KEY (created_by) REFERENCES users(id) ON DELETE SET NULL
);

CREATE INDEX idx_correlation_rules_active ON correlation_rules(is_active);
CREATE INDEX idx_correlation_rules_rule_json_gin ON correlation_rules USING GIN (rule_json);

-- Analysis jobs
CREATE TABLE analysis_jobs (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  incident_id UUID NOT NULL,
  status VARCHAR(50) NOT NULL DEFAULT 'PENDING',
  parameters JSONB,
  logs JSONB,
  started_at TIMESTAMPTZ,
  completed_at TIMESTAMPTZ,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  created_by UUID,
  version INTEGER NOT NULL DEFAULT 0,
  CONSTRAINT fk_analysis_incident FOREIGN KEY (incident_id) REFERENCES incidents(id) ON DELETE RESTRICT,
  CONSTRAINT fk_analysis_created_by FOREIGN KEY (created_by) REFERENCES users(id) ON DELETE SET NULL,
  CONSTRAINT chk_analysis_status CHECK (status IN ('PENDING','RUNNING','SUCCEEDED','FAILED'))
);

CREATE INDEX idx_analysis_incident_id ON analysis_jobs(incident_id);
CREATE INDEX idx_analysis_status ON analysis_jobs(status);

-- RCA reports
CREATE TABLE rca_reports (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  incident_id UUID NOT NULL,
  analysis_job_id UUID,
  summary TEXT,
  probable_root_cause TEXT,
  confidence_score NUMERIC(5,4),
  supporting_evidence JSONB,
  recommended_actions JSONB,
  ai_provider VARCHAR(200),
  ai_model VARCHAR(200),
  generated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  created_by UUID,
  version INTEGER NOT NULL DEFAULT 0,
  CONSTRAINT fk_rca_incident FOREIGN KEY (incident_id) REFERENCES incidents(id) ON DELETE RESTRICT,
  CONSTRAINT fk_rca_analysis_job FOREIGN KEY (analysis_job_id) REFERENCES analysis_jobs(id) ON DELETE SET NULL,
  CONSTRAINT fk_rca_created_by FOREIGN KEY (created_by) REFERENCES users(id) ON DELETE SET NULL,
  CONSTRAINT chk_confidence_score CHECK (confidence_score IS NULL OR (confidence_score >= 0 AND confidence_score <= 1))
);

CREATE INDEX idx_rca_incident_id ON rca_reports(incident_id);
CREATE INDEX idx_rca_generated_at ON rca_reports(generated_at);
CREATE INDEX idx_rca_supporting_evidence_gin ON rca_reports USING GIN (supporting_evidence);
CREATE INDEX idx_rca_recommended_actions_gin ON rca_reports USING GIN (recommended_actions);

-- Remediation plans
CREATE TABLE remediation_plans (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  incident_id UUID NOT NULL,
  title VARCHAR(500) NOT NULL,
  description TEXT,
  risk_level VARCHAR(20) NOT NULL DEFAULT 'LOW',
  requires_approval BOOLEAN NOT NULL DEFAULT false,
  approval_policy_snapshot JSONB,
  status VARCHAR(50) NOT NULL DEFAULT 'PENDING',
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  created_by UUID,
  version INTEGER NOT NULL DEFAULT 0,
  CONSTRAINT fk_remediation_incident FOREIGN KEY (incident_id) REFERENCES incidents(id) ON DELETE RESTRICT,
  CONSTRAINT fk_remediation_created_by FOREIGN KEY (created_by) REFERENCES users(id) ON DELETE SET NULL,
  CONSTRAINT chk_remediation_risk_level CHECK (risk_level IN ('LOW','MEDIUM','HIGH','CRITICAL')),
  CONSTRAINT chk_remediation_status CHECK (status IN ('PENDING','EXECUTING','COMPLETED','FAILED'))
);

CREATE INDEX idx_remediation_incident_id ON remediation_plans(incident_id);
CREATE INDEX idx_remediation_status ON remediation_plans(status);
CREATE INDEX idx_remediation_risk_level ON remediation_plans(risk_level);

-- Remediation steps
CREATE TABLE remediation_steps (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  remediation_plan_id UUID NOT NULL,
  step_order INTEGER NOT NULL,
  action_type VARCHAR(100) NOT NULL,
  target TEXT,
  parameters JSONB,
  rollback_parameters JSONB,
  timeout_seconds INTEGER,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  CONSTRAINT fk_steps_plan FOREIGN KEY (remediation_plan_id) REFERENCES remediation_plans(id) ON DELETE RESTRICT,
  CONSTRAINT chk_steps_order CHECK (step_order > 0),
  CONSTRAINT chk_steps_timeout CHECK (timeout_seconds IS NULL OR timeout_seconds > 0),
  CONSTRAINT chk_action_type CHECK (action_type IN (
    'RESTART_POD', 'SCALE_DEPLOYMENT', 'ROLLBACK_DEPLOYMENT', 'RESTART_SERVICE', 'CLEAR_CACHE', 'RESTART_CONSUMER', 'NO_ACTION'
  ))
);

CREATE UNIQUE INDEX ux_steps_plan_order ON remediation_steps(remediation_plan_id, step_order);
CREATE INDEX idx_steps_parameters_gin ON remediation_steps USING GIN (parameters);

-- Approval requests
CREATE TABLE approval_requests (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  remediation_plan_id UUID,
  incident_id UUID,
  requested_by UUID,
  status VARCHAR(50) NOT NULL DEFAULT 'PENDING',
  approver_user_id UUID,
  comments TEXT,
  requested_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  resolved_at TIMESTAMPTZ,
  correlation_id UUID,
  workflow_snapshot JSONB,
  CONSTRAINT fk_approval_plan FOREIGN KEY (remediation_plan_id) REFERENCES remediation_plans(id) ON DELETE RESTRICT,
  CONSTRAINT fk_approval_incident FOREIGN KEY (incident_id) REFERENCES incidents(id) ON DELETE RESTRICT,
  CONSTRAINT fk_approval_requested_by FOREIGN KEY (requested_by) REFERENCES users(id) ON DELETE SET NULL,
  CONSTRAINT fk_approval_approver FOREIGN KEY (approver_user_id) REFERENCES users(id) ON DELETE SET NULL,
  CONSTRAINT chk_approval_status CHECK (status IN ('PENDING','APPROVED','REJECTED','TIMED_OUT'))
);

CREATE INDEX idx_approval_status ON approval_requests(status);
CREATE INDEX idx_approval_requested_by ON approval_requests(requested_by);
CREATE INDEX idx_approval_approver_user_id ON approval_requests(approver_user_id);

-- Execution records
CREATE TABLE execution_records (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  remediation_plan_id UUID,
  incident_id UUID,
  started_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  completed_at TIMESTAMPTZ,
  status VARCHAR(50) NOT NULL DEFAULT 'RUNNING',
  logs JSONB,
  executor_type VARCHAR(100),
  executor_metadata JSONB,
  rollback_performed BOOLEAN NOT NULL DEFAULT false,
  created_by UUID,
  verification_status VARCHAR(50) NOT NULL DEFAULT 'NOT_STARTED',
  verified_at TIMESTAMPTZ,
  verification_details JSONB,
  version INTEGER NOT NULL DEFAULT 0,
  CONSTRAINT fk_execution_plan FOREIGN KEY (remediation_plan_id) REFERENCES remediation_plans(id) ON DELETE RESTRICT,
  CONSTRAINT fk_execution_incident FOREIGN KEY (incident_id) REFERENCES incidents(id) ON DELETE RESTRICT,
  CONSTRAINT fk_execution_created_by FOREIGN KEY (created_by) REFERENCES users(id) ON DELETE SET NULL,
  CONSTRAINT chk_execution_status CHECK (status IN ('RUNNING','SUCCEEDED','FAILED','ROLLED_BACK')),
  CONSTRAINT chk_verification_status CHECK (verification_status IN ('NOT_STARTED','PENDING','VERIFYING','PASSED','FAILED'))
);

CREATE INDEX idx_execution_incident_id ON execution_records(incident_id);
CREATE INDEX idx_execution_plan_id ON execution_records(remediation_plan_id);
CREATE INDEX idx_execution_status ON execution_records(status);
CREATE INDEX idx_execution_verification_status ON execution_records(verification_status);
CREATE INDEX idx_execution_started_at ON execution_records(started_at);
CREATE INDEX idx_execution_logs_gin ON execution_records USING GIN (logs);

-- Audit entries (append-only)
CREATE TABLE audit_entries (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  actor_user_id UUID,
  actor_service VARCHAR(200),
  action VARCHAR(200) NOT NULL,
  entity_type VARCHAR(200),
  entity_id UUID,
  timestamp TIMESTAMPTZ NOT NULL DEFAULT now(),
  correlation_id UUID,
  previous_state JSONB,
  new_state JSONB,
  metadata JSONB,
  CONSTRAINT fk_audit_actor FOREIGN KEY (actor_user_id) REFERENCES users(id) ON DELETE SET NULL
);

CREATE INDEX idx_audit_timestamp ON audit_entries(timestamp);
CREATE INDEX idx_audit_actor_user_id ON audit_entries(actor_user_id);
CREATE INDEX idx_audit_entity ON audit_entries(entity_type, entity_id);
CREATE INDEX idx_audit_correlation_id ON audit_entries(correlation_id);
CREATE INDEX idx_audit_metadata_gin ON audit_entries USING GIN (metadata);

-- Seed initial roles (id will be generated; ON CONFLICT ensures idempotency)
INSERT INTO roles (name, description) VALUES
  ('ADMIN', 'Platform administrators with full access'),
  ('SRE', 'Site reliability engineers'),
  ('DEVELOPER', 'Application developers'),
  ('APPROVER', 'Users able to approve risky actions'),
  ('VIEWER', 'Read-only access for observers')
ON CONFLICT (name) DO NOTHING;

-- End of migration

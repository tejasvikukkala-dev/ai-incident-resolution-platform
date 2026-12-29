# Database migration, backup and disaster recovery

V10 adds a partial index for pending aggregate order. Schedule the index build during a low-write window before rolling out the dispatcher.

V1–V9 are already applied and unchanged; their SHA-256 inventory is in `docs/phase7/migration-checksums.json`.
New schema changes must use V11+ additive expand/contract migrations. Production app startup runs Hibernate
validate and Flyway is disabled. A separate least-privilege migration identity runs the exact release SQL after
backup/rehearsal; the application identity needs DML and sequence privileges only, not schema ownership or extension
creation. RDS extension support/version/parameter groups must be validated first; bootstrap pgcrypto/pgvector with
a reviewed privileged database role, never grant that role to the running app.

Forward migration procedure: snapshot/PITR checkpoint → restore rehearsal → compatibility review for old/new app
versions → lock/statement-timeout review → serialized migration job → Flyway validate → schema smoke tests → gated
application rollout. Do not use clean, baseline-on-migrate or repair to hide a checksum mismatch. A mismatch stops
release. Add indexes concurrently when justified and account for Flyway transaction rules in a new migration.

Rollback means first roll back a backward-compatible application image. Prefer an additive corrective migration;
Flyway community does not automatically reverse schema/data changes. An incompatible/destructive migration needs
explicit approval and a point-in-time restore into a NEW database, then controlled cutover—never overwrite the
original during incident response. Coordinate outbox/inbox/execution fencing across any restore.

RDS design: Multi-AZ, KMS encryption, private security groups, automated backups and PITR, reviewed 7–35 day
retention, cross-account/region copies according to business policy. Hikari default maximum 10 connections per
pod: reserve migration/admin capacity and multiply by maximum HPA replicas before sizing PostgreSQL.

Illustrative objectives (not measured guarantees): RPO ≤ 5 minutes for PostgreSQL PITR and RTO ≤ 60 minutes after
approved cutover. Exercise restores quarterly and record actual timings. Logical pg_dump/pg_restore is useful for
portability and isolated rehearsals but not a substitute for continuous WAL/PITR. Use secret-managed pgpass or
short-lived credentials; never place passwords in command arguments or backup filenames. Encrypt backups.

Recovery order: disable execution/freeze integrations → restore configuration/secret references → PostgreSQL +
Flyway history → Redis (fresh) → Kafka topics/offset strategy → application with execution disabled → reconcile
external workload state against durable execution intents → monitoring → manual review before any future action.

PostgreSQL backups include incident knowledge, RCA, raw grounding audit and vector data. Validate extension
version and dimensions on restore. Rebuild embeddings only for missing content using the original model/version;
re-embedding changed spaces is a planned migration. Reconcile Kafka offset/inbox/outbox replay explicitly: database
restore can lose deduplication records for previously executed external actions. Never blindly replay remediation
commands. Redis leases/cache are ephemeral and rebuilt; loss must not clear a durable uncertain-operation fence.
IAM/configuration/images/chart versions and secret recovery procedures are part of the DR inventory.

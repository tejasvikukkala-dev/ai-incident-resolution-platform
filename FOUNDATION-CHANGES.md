# Foundation change inventory

This inventory covers the current foundation-build pass. The standalone exercise cleanup was completed in the preceding approved pass. No files were deleted in this pass. V1 is byte-for-byte unchanged.

## Modified files (5)

- `pom.xml`
- `src/main/java/com/incidentresolution/common/config/SecurityConfig.java`
- `src/main/java/com/incidentresolution/common/error/GlobalExceptionHandler.java`
- `src/main/resources/application-dev.yml`
- `src/main/resources/application.yml`

## Created files (83)

- `.env.example`
- `.gitignore`
- `.mvn/wrapper/maven-wrapper.properties`
- `FOUNDATION-CHANGES.md`
- `README.md`
- `compose.yml`
- `mvnw`
- `mvnw.cmd`
- `src/main/java/com/incidentresolution/alert/controller/AlertController.java`
- `src/main/java/com/incidentresolution/alert/dto/AlertSummary.java`
- `src/main/java/com/incidentresolution/alert/entity/Alert.java`
- `src/main/java/com/incidentresolution/alert/mapper/AlertMapper.java`
- `src/main/java/com/incidentresolution/alert/package-info.java`
- `src/main/java/com/incidentresolution/alert/repository/AlertRepository.java`
- `src/main/java/com/incidentresolution/alert/service/AlertService.java`
- `src/main/java/com/incidentresolution/analysis/entity/AnalysisJob.java`
- `src/main/java/com/incidentresolution/analysis/entity/RcaReport.java`
- `src/main/java/com/incidentresolution/analysis/package-info.java`
- `src/main/java/com/incidentresolution/analysis/repository/AnalysisJobRepository.java`
- `src/main/java/com/incidentresolution/analysis/repository/RcaReportRepository.java`
- `src/main/java/com/incidentresolution/analysis/service/AnalysisService.java`
- `src/main/java/com/incidentresolution/approval/controller/ApprovalController.java`
- `src/main/java/com/incidentresolution/approval/dto/ApprovalSummary.java`
- `src/main/java/com/incidentresolution/approval/entity/ApprovalRequest.java`
- `src/main/java/com/incidentresolution/approval/mapper/ApprovalRequestMapper.java`
- `src/main/java/com/incidentresolution/approval/package-info.java`
- `src/main/java/com/incidentresolution/approval/repository/ApprovalRequestRepository.java`
- `src/main/java/com/incidentresolution/approval/service/ApprovalService.java`
- `src/main/java/com/incidentresolution/audit/controller/AuditController.java`
- `src/main/java/com/incidentresolution/audit/dto/AuditSummary.java`
- `src/main/java/com/incidentresolution/audit/entity/AuditEntry.java`
- `src/main/java/com/incidentresolution/audit/mapper/AuditEntryMapper.java`
- `src/main/java/com/incidentresolution/audit/package-info.java`
- `src/main/java/com/incidentresolution/audit/repository/AuditEntryRepository.java`
- `src/main/java/com/incidentresolution/audit/service/AuditService.java`
- `src/main/java/com/incidentresolution/auth/config/AuthenticationConfig.java`
- `src/main/java/com/incidentresolution/auth/entity/Role.java`
- `src/main/java/com/incidentresolution/auth/entity/UserAccount.java`
- `src/main/java/com/incidentresolution/auth/entity/UserRole.java`
- `src/main/java/com/incidentresolution/auth/entity/UserRoleId.java`
- `src/main/java/com/incidentresolution/auth/package-info.java`
- `src/main/java/com/incidentresolution/auth/repository/RoleRepository.java`
- `src/main/java/com/incidentresolution/auth/repository/UserAccountRepository.java`
- `src/main/java/com/incidentresolution/auth/repository/UserRoleRepository.java`
- `src/main/java/com/incidentresolution/auth/service/AuthService.java`
- `src/main/java/com/incidentresolution/common/config/RedisConfig.java`
- `src/main/java/com/incidentresolution/common/health/KafkaHealthIndicator.java`
- `src/main/java/com/incidentresolution/common/package-info.java`
- `src/main/java/com/incidentresolution/correlation/entity/CorrelationRule.java`
- `src/main/java/com/incidentresolution/correlation/package-info.java`
- `src/main/java/com/incidentresolution/correlation/repository/CorrelationRuleRepository.java`
- `src/main/java/com/incidentresolution/correlation/service/CorrelationService.java`
- `src/main/java/com/incidentresolution/incident/controller/IncidentController.java`
- `src/main/java/com/incidentresolution/incident/dto/IncidentSummary.java`
- `src/main/java/com/incidentresolution/incident/entity/Incident.java`
- `src/main/java/com/incidentresolution/incident/entity/IncidentAlert.java`
- `src/main/java/com/incidentresolution/incident/entity/IncidentTimeline.java`
- `src/main/java/com/incidentresolution/incident/entity/ManagedService.java`
- `src/main/java/com/incidentresolution/incident/mapper/IncidentMapper.java`
- `src/main/java/com/incidentresolution/incident/package-info.java`
- `src/main/java/com/incidentresolution/incident/repository/IncidentAlertRepository.java`
- `src/main/java/com/incidentresolution/incident/repository/IncidentRepository.java`
- `src/main/java/com/incidentresolution/incident/repository/IncidentTimelineRepository.java`
- `src/main/java/com/incidentresolution/incident/repository/ManagedServiceRepository.java`
- `src/main/java/com/incidentresolution/incident/service/IncidentService.java`
- `src/main/java/com/incidentresolution/knowledge/package-info.java`
- `src/main/java/com/incidentresolution/knowledge/service/KnowledgeService.java`
- `src/main/java/com/incidentresolution/messaging/config/KafkaConfig.java`
- `src/main/java/com/incidentresolution/messaging/event/AlertReceived.java`
- `src/main/java/com/incidentresolution/messaging/event/DomainEvent.java`
- `src/main/java/com/incidentresolution/messaging/package-info.java`
- `src/main/java/com/incidentresolution/remediation/entity/RemediationPlan.java`
- `src/main/java/com/incidentresolution/remediation/entity/RemediationStep.java`
- `src/main/java/com/incidentresolution/remediation/package-info.java`
- `src/main/java/com/incidentresolution/remediation/repository/RemediationPlanRepository.java`
- `src/main/java/com/incidentresolution/remediation/repository/RemediationStepRepository.java`
- `src/main/java/com/incidentresolution/remediation/service/RemediationService.java`
- `src/main/java/com/incidentresolution/remediationexecution/entity/ExecutionRecord.java`
- `src/main/java/com/incidentresolution/remediationexecution/package-info.java`
- `src/main/java/com/incidentresolution/remediationexecution/repository/ExecutionRecordRepository.java`
- `src/main/java/com/incidentresolution/remediationexecution/service/RemediationExecutionService.java`
- `src/test/java/com/incidentresolution/FoundationIT.java`
- `src/test/java/com/incidentresolution/FoundationWebTest.java`

## Verification results

- Docker Desktop 4.90.0 / Engine 29.7.2 installed in `/Applications/Docker.app` using the official Apple Silicon distribution. CLI tools are in `~/.docker/bin`; the user socket is `~/.docker/run/docker.sock`. No shell dotfiles were edited.
- `pom.xml` now pins Testcontainers 1.21.4 to resolve the Docker client incompatibility encountered with Boot 3.2's default version. This changes test dependencies only.
- Maven wrapper 3.3.2 / Maven 3.9.9 generated successfully.
- `./mvnw -B -ntp -Dmaven.repo.local=/tmp/incident-foundation-m2 -Pintegration verify`: BUILD SUCCESS. Six HTTP/security/error tests plus four Docker integration tests passed, with no failures, errors or skipped tests.
- Compilation targets Java 17; verification used the installed OpenJDK 18.0.1 runtime.
- All 16 JPA table mappings passed Hibernate schema validation against Flyway V1.
- Compose PostgreSQL 16.4, Redis 7.2.5 and Apache Kafka 3.9.1 are running and healthy.
- V1 applied successfully, and all five seeded roles were confirmed. V1 remains byte-for-byte unchanged from the preceding approved cleanup.
- Integration checks verified JSONB persistence, alert external-ID uniqueness per source, Redis set/get, Kafka publish/consume and authenticated/anonymous health.
- Local Redis returned `PONG`; Kafka lists `incident-resolution.domain-events.v1`.
- The dev application is running at `http://127.0.0.1:8080`. Public `/actuator/health` and `/actuator/health/readiness` return `UP`; authenticated health reports `db`, `redis` and `kafka` all `UP`.
- The verified application process uses `/tmp/incident-resolution-running.jar` (PID 12243), a stable copy of the packaged JAR, so later builds do not replace its open archive. To stop this specific run, use `kill 12243`; then use the README commands for a new foreground run.
- One non-blocking warning remains: Flyway 9.22.3's tested PostgreSQL support range ends at 15. Migration, validation and integration checks passed on PostgreSQL 16.4. No database downgrade or schema change was performed.

## Remaining skeletons

Business service implementations, domain REST operations, Kafka business producers/listeners, knowledge retrieval and remediation execution remain unimplemented. The four authenticated API skeletons return HTTP 501. AI, Ollama, pgvector/RAG, Kubernetes execution, frontend and monitoring stack remain out of scope.

Build output is under ignored `target/`, including the executable JAR, compiled classes, Maven metadata and Surefire/Failsafe reports. These generated files are not source changes.

See [README.md](README.md) for exact startup, verification and shutdown commands.

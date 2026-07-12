# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## What this is

Cate ("Ephemeral Kubernetes cluster manager") is a Spring Boot 3 / Java 21 service that provisions
short-lived, isolated Kubernetes environments on demand. Given a REST request, it spins up a
`vcluster` (a virtual cluster running inside a namespace of the host cluster), installs a caller-supplied
list of Helm releases into it, and tears the whole thing down automatically after a TTL or on request.

## Common commands

```bash
./mvnw test                       # unit tests
./mvnw verify -Pit                # unit + integration tests (*IT.java, uses Testcontainers/k3s)
./mvnw test -Dtest=RunOrchestratorTest            # single test class
./mvnw test -Dtest=RunOrchestratorTest#methodName # single test method
./mvnw -DskipTests package        # build the jar (same as the Dockerfile build stage)
./mvnw spring-boot:run            # run locally (uses in-memory H2 by default, see application.yaml)
docker build -t cate .            # build the container image
```

There is no separate lint command configured; rely on `./mvnw test`/`verify` and compilation.

Integration tests (`*IT.java`) are wired to the `maven-failsafe-plugin` and only run under the `it`
Maven profile; `./mvnw test` alone only runs `*Test.java` unit tests.

## Architecture

### The Run state machine

Everything revolves around a `Run` (`domain/Run.java`), a JPA entity persisted to Postgres (H2 in-memory
for local/dev, see `application.yaml` vs `application-prod.yaml`). A run moves through
`RunPhase` (`domain/RunPhase.java`):

```
PENDING -> PROVISIONING -> DEPLOYING -> READY -> DESTROYING -> COMPLETED
                                                                     \-> FAILED
```

- `RunService` (`orchestration/RunService.java`) is the transactional façade behind the REST layer:
  creating/reading/listing runs and requesting teardown are fast DB operations only. It never does the
  slow provisioning/deploy/teardown work itself.
- `RunOrchestrator` (`orchestration/RunOrchestrator.java`) does the actual work, driving a run through
  the phases above. Its `start`/`teardown` methods are `@Async("runExecutor")` so the REST request returns
  immediately (HTTP 202) while work happens on a background thread pool (configured in
  `config/AsyncConfig.java`, sizes from `cate.async.*`).
- `RunStateWriter` persists each phase transition in its own transaction, so partial progress survives
  even if a later step in the same orchestration run fails.
- `TtlWatcher` (`orchestration/TtlWatcher.java`) is a `@Scheduled` job (every 30s) that tears down `READY`
  runs whose `readyAt + ttlSeconds` has passed.
- `RunRecovery` (`orchestration/RunRecovery.java`) runs once at startup and force-teardowns any run left
  in a transient phase (`PROVISIONING`/`DEPLOYING`/`DESTROYING`) — these are assumed to be from a pod
  restart mid-operation.

### Provisioning and deployment pipeline

Two pluggable stages, both driven by `RunOrchestrator`:

1. **Cluster provisioning** — `ClusterProvisioner` interface, implemented by `VclusterProvisioner`
   (`cluster/VclusterProvisioner.java`). Creates a dedicated host namespace (`cate.host-namespace-prefix`
   + run ID), Helm-installs the loft.sh `vcluster` chart into it, waits for the StatefulSet to become
   ready, then pulls the generated kubeconfig Secret and rewrites its server URL to the in-cluster DNS
   name so the Cate pod itself can reach the new vcluster. Returns a `KubeConfigRef`.
2. **Release deployment** — `Deployer` interface, implemented by `HelmDeployer`
   (`deploy/HelmDeployer.java`). Takes the `KubeConfigRef` from step 1 and sequentially Helm-installs each
   `HelmReleaseSpec` from the run's request body into the vcluster. First failure aborts the remaining
   releases and fails the run (which triggers a best-effort teardown).

Both stages talk to Helm via `HelmRunner` (interface) / `HelmJavaRunner` (impl, wraps the `helm-java`
library) — not the `helm` CLI. Kubernetes API access to the *host* cluster uses the fabric8
`KubernetesClient` configured in `config/KubernetesClientConfig.java`.

### Teardown

`ClusterTeardown` / `VclusterTeardown` (`teardown/`) deletes the run's host namespace, which cascades away
the vcluster and everything deployed inside it — this is why "teardown" is a single operation regardless
of how many Helm releases were installed.

### Web layer

`RunController` (`web/RunController.java`) exposes `POST/GET/DELETE /api/v1/runs`. Request/response
shapes live in `web/dto/` (`CreateRunRequest`, `HelmReleaseSpec`, `RunResponse`); `RunSpec` in
`orchestration/` is the internal representation stored as JSON in `Run.specJson` (serialized/deserialized
via Jackson in `RunService`). `GlobalExceptionHandler` maps domain exceptions (e.g. `RunNotFoundException`)
to HTTP responses. OpenAPI/Swagger UI is enabled via springdoc (`config/OpenApiConfig.java`).

### Persistence

Flyway migrations live in `src/main/resources/db/migration` (`V1__runs.sql` defines the `runs` table).
`spring.jpa.hibernate.ddl-auto` is `validate` — schema changes must go through a new Flyway migration, not
entity annotation changes alone.

### Deployment

`deploy/*.yaml` are the Kubernetes manifests for running Cate itself in-cluster (namespace, RBAC via
`clusterrole`/`clusterrolebinding`, service account, Deployment, Service) — Cate needs cluster-wide
permissions on the host cluster to create namespaces and install vcluster into them. The `Dockerfile` is a
two-stage build: `eclipse-temurin:21-jdk` to run `./mvnw package`, then `eclipse-temurin:21-jre` to run the
jar as a non-root `cate` user on port 8080.

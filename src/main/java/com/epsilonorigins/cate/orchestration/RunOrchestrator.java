package com.epsilonorigins.cate.orchestration;

import com.epsilonorigins.cate.cluster.ClusterProvisioner;
import com.epsilonorigins.cate.cluster.KubeConfigRef;
import com.epsilonorigins.cate.deploy.Deployer;
import com.epsilonorigins.cate.deploy.DeploymentException;
import com.epsilonorigins.cate.domain.ReleaseStatus;
import com.epsilonorigins.cate.domain.Run;
import com.epsilonorigins.cate.domain.RunPhase;
import com.epsilonorigins.cate.domain.RunRepository;
import com.epsilonorigins.cate.teardown.ClusterTeardown;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Lazy;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

/**
 * Drives each Run through the state machine:
 *
 *   PENDING -> PROVISIONING -> DEPLOYING -> READY -> DESTROYING -> COMPLETED
 *                                                                       \
 *                                                                        -> FAILED
 *
 * Long-running steps run on the "runExecutor" so the REST request returns
 * immediately. Every state transition is persisted via RunStateWriter in
 * its own transaction.
 */
@Component
public class RunOrchestrator {

    private static final Logger log = LoggerFactory.getLogger(RunOrchestrator.class);

    private final RunRepository repo;
    private final ClusterProvisioner provisioner;
    private final Deployer deployer;
    private final ClusterTeardown teardown;
    private final RunStateWriter state;
    private final RunService runService;

    public RunOrchestrator(RunRepository repo,
                           ClusterProvisioner provisioner,
                           Deployer deployer,
                           ClusterTeardown teardown,
                           RunStateWriter state,
                           @Lazy RunService runService) {
        this.repo = repo;
        this.provisioner = provisioner;
        this.deployer = deployer;
        this.teardown = teardown;
        this.state = state;
        this.runService = runService;
    }

    @Async("runExecutor")
    public void start(UUID runId) {
        log.info("Orchestrating run {}", runId);
        Run run = loadOrSkip(runId);
        if (run == null) return;
        RunSpec spec = runService.deserialize(run.getSpecJson());

        KubeConfigRef kubeConfig;
        try {
            state.transitionTo(runId, RunPhase.PROVISIONING);
            kubeConfig = provisioner.provision(runId);
        } catch (RuntimeException e) {
            state.fail(runId, "provisioning failed: " + e.getMessage());
            return;
        }

        try {
            state.transitionTo(runId, RunPhase.DEPLOYING);
            List<ReleaseStatus> statuses = deployer.deploy(kubeConfig, spec.releases());
            state.recordReleaseStatuses(runId, statuses);
        } catch (DeploymentException e) {
            state.recordReleaseStatuses(runId, e.getReleaseStatuses());
            state.fail(runId, "deployment failed: " + e.getMessage());
            safeTeardown(runId);
            return;
        } catch (RuntimeException e) {
            state.fail(runId, "deployment failed: " + e.getMessage());
            safeTeardown(runId);
            return;
        }

        state.markReady(runId);
        log.info("Run {} is READY", runId);
    }

    @Async("runExecutor")
    public void teardown(UUID runId) {
        Run run = loadOrSkip(runId);
        if (run == null) return;
        state.transitionTo(runId, RunPhase.DESTROYING);
        try {
            teardown.teardown(run.getHostNamespace());
        } catch (RuntimeException e) {
            state.fail(runId, "teardown failed: " + e.getMessage());
            return;
        }
        state.complete(runId);
    }

    private void safeTeardown(UUID runId) {
        try {
            Run run = repo.findById(runId).orElse(null);
            if (run == null || run.getHostNamespace() == null) return;
            teardown.teardown(run.getHostNamespace());
        } catch (RuntimeException e) {
            log.warn("Best-effort teardown of run {} failed: {}", runId, e.getMessage());
        }
    }

    private Run loadOrSkip(UUID runId) {
        Run run = repo.findById(runId).orElse(null);
        if (run == null) {
            log.warn("Run {} vanished before orchestration", runId);
            return null;
        }
        if (run.getPhase().isTerminal()) {
            log.info("Run {} already terminal ({}); skipping", runId, run.getPhase());
            return null;
        }
        return run;
    }
}

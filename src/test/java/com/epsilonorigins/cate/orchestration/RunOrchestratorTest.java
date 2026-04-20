package com.epsilonorigins.cate.orchestration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.epsilonorigins.cate.cluster.ClusterProvisioner;
import com.epsilonorigins.cate.cluster.KubeConfigRef;
import com.epsilonorigins.cate.cluster.ProvisioningException;
import com.epsilonorigins.cate.deploy.Deployer;
import com.epsilonorigins.cate.deploy.DeploymentException;
import com.epsilonorigins.cate.domain.ReleaseStatus;
import com.epsilonorigins.cate.domain.Run;
import com.epsilonorigins.cate.domain.RunPhase;
import com.epsilonorigins.cate.domain.RunRepository;
import com.epsilonorigins.cate.teardown.ClusterTeardown;
import com.epsilonorigins.cate.web.dto.HelmReleaseSpec;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class RunOrchestratorTest {

    private RunRepository repo;
    private ClusterProvisioner provisioner;
    private Deployer deployer;
    private ClusterTeardown teardown;
    private RunStateWriter state;
    private RunService runService;
    private RunOrchestrator orchestrator;

    private UUID runId;
    private Run run;

    @BeforeEach
    void setUp() {
        repo = mock(RunRepository.class);
        provisioner = mock(ClusterProvisioner.class);
        deployer = mock(Deployer.class);
        teardown = mock(ClusterTeardown.class);
        state = mock(RunStateWriter.class);
        runService = mock(RunService.class);
        orchestrator = new RunOrchestrator(repo, provisioner, deployer, teardown, state, runService);

        runId = UUID.randomUUID();
        run = new Run(runId, "demo", "{}", 60);
        run.setHostNamespace("cate-run-" + runId);
        when(repo.findById(runId)).thenReturn(Optional.of(run));
        when(runService.deserialize(any()))
                .thenReturn(new RunSpec("demo", 60,
                        List.of(new HelmReleaseSpec("app", "chart", "1", "https://r", "default", null))));
    }

    @Test
    void happyPathDrivesReady() {
        var kube = new KubeConfigRef("config", "https://svc", run.getHostNamespace());
        when(provisioner.provision(runId)).thenReturn(kube);
        when(deployer.deploy(eq(kube), any())).thenReturn(List.of(
                ReleaseStatus.pending("app", "chart", "1")));

        orchestrator.start(runId);

        verify(state).transitionTo(runId, RunPhase.PROVISIONING);
        verify(state).transitionTo(runId, RunPhase.DEPLOYING);
        verify(state).recordReleaseStatuses(eq(runId), any());
        verify(state).markReady(runId);
        verify(state, never()).fail(eq(runId), anyString());
    }

    @Test
    void provisioningFailureMarksFailed() {
        when(provisioner.provision(runId)).thenThrow(new ProvisioningException("boom"));

        orchestrator.start(runId);

        verify(state).transitionTo(runId, RunPhase.PROVISIONING);
        verify(state).fail(eq(runId), anyString());
        verify(state, never()).markReady(runId);
        verify(deployer, never()).deploy(any(), any());
    }

    @Test
    void deploymentFailureMarksFailedAndTearsDown() {
        var kube = new KubeConfigRef("config", "https://svc", run.getHostNamespace());
        when(provisioner.provision(runId)).thenReturn(kube);
        DeploymentException boom = new DeploymentException("boom", new RuntimeException(),
                List.of(ReleaseStatus.pending("app", "chart", "1")));
        when(deployer.deploy(eq(kube), any())).thenThrow(boom);

        orchestrator.start(runId);

        verify(state).recordReleaseStatuses(eq(runId), any());
        verify(state).fail(eq(runId), anyString());
        verify(teardown).teardown(run.getHostNamespace());
    }

    @Test
    void teardownDrivesCompleted() {
        orchestrator.teardown(runId);

        verify(state).transitionTo(runId, RunPhase.DESTROYING);
        verify(teardown).teardown(run.getHostNamespace());
        verify(state).complete(runId);
    }

    @Test
    void teardownFailureMarksFailed() {
        org.mockito.Mockito.doThrow(new RuntimeException("nope"))
                .when(teardown).teardown(anyString());

        orchestrator.teardown(runId);

        verify(state).fail(eq(runId), anyString());
        verify(state, never()).complete(runId);
    }

    @Test
    void alreadyTerminalSkipped() {
        run.setPhase(RunPhase.COMPLETED);

        orchestrator.start(runId);

        verify(provisioner, never()).provision(any());
        verify(state, never()).transitionTo(any(), any());
    }

    @Test
    void runPhaseIsTerminalCorrect() {
        assertThat(RunPhase.COMPLETED.isTerminal()).isTrue();
        assertThat(RunPhase.FAILED.isTerminal()).isTrue();
        assertThat(RunPhase.READY.isTerminal()).isFalse();
    }
}

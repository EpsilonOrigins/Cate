package com.epsilonorigins.cate.orchestration;

import com.epsilonorigins.cate.domain.Run;
import com.epsilonorigins.cate.domain.RunPhase;
import com.epsilonorigins.cate.domain.RunRepository;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * On application start, any run left in a transient phase is assumed to have been
 * interrupted by a restart. We route each one through the normal teardown path,
 * which deletes the host namespace (a no-op if the namespace never got created).
 */
@Component
public class RunRecovery implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(RunRecovery.class);

    private final RunRepository repo;
    private final RunOrchestrator orchestrator;

    public RunRecovery(RunRepository repo, RunOrchestrator orchestrator) {
        this.repo = repo;
        this.orchestrator = orchestrator;
    }

    @Override
    public void run(org.springframework.boot.ApplicationArguments args) {
        List<Run> stuck = repo.findByPhaseIn(List.of(
                RunPhase.PROVISIONING, RunPhase.DEPLOYING, RunPhase.DESTROYING));
        for (Run run : stuck) {
            log.warn("Recovering run {} from phase {} via teardown", run.getId(), run.getPhase());
            orchestrator.teardown(run.getId());
        }
    }
}

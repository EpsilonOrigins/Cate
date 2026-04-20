package com.epsilonorigins.cate.orchestration;

import com.epsilonorigins.cate.domain.Run;
import com.epsilonorigins.cate.domain.RunPhase;
import com.epsilonorigins.cate.domain.RunRepository;
import java.time.Instant;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Periodically scans for READY runs whose TTL has elapsed and requests teardown.
 */
@Component
public class TtlWatcher {

    private static final Logger log = LoggerFactory.getLogger(TtlWatcher.class);

    private final RunRepository repo;
    private final RunOrchestrator orchestrator;

    public TtlWatcher(RunRepository repo, RunOrchestrator orchestrator) {
        this.repo = repo;
        this.orchestrator = orchestrator;
    }

    @Scheduled(fixedDelayString = "PT30S", initialDelayString = "PT15S")
    public void enforceTtls() {
        Instant now = Instant.now();
        List<Run> ready = repo.findByPhaseIn(List.of(RunPhase.READY));
        for (Run run : ready) {
            if (run.getReadyAt() == null || run.getTtlSeconds() <= 0) continue;
            Instant expiresAt = run.getReadyAt().plusSeconds(run.getTtlSeconds());
            if (now.isAfter(expiresAt)) {
                log.info("Run {} exceeded TTL (readyAt={}, ttl={}s); tearing down",
                        run.getId(), run.getReadyAt(), run.getTtlSeconds());
                orchestrator.teardown(run.getId());
            }
        }
    }
}

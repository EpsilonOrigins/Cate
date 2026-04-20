package com.epsilonorigins.cate.orchestration;

import com.epsilonorigins.cate.domain.ReleaseStatus;
import com.epsilonorigins.cate.domain.Run;
import com.epsilonorigins.cate.domain.RunPhase;
import com.epsilonorigins.cate.domain.RunRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * All run-state mutations go through this bean so that @Transactional
 * boundaries are honoured by Spring's proxy (self-invocation from the
 * async orchestrator would bypass the proxy otherwise).
 */
@Component
public class RunStateWriter {

    private static final Logger log = LoggerFactory.getLogger(RunStateWriter.class);

    private final RunRepository repo;
    private final ObjectMapper mapper;

    public RunStateWriter(RunRepository repo, ObjectMapper mapper) {
        this.repo = repo;
        this.mapper = mapper;
    }

    @Transactional
    public void transitionTo(UUID runId, RunPhase phase) {
        Run run = require(runId);
        run.setPhase(phase);
        run.touch();
    }

    @Transactional
    public void markReady(UUID runId) {
        Run run = require(runId);
        run.setPhase(RunPhase.READY);
        run.setReadyAt(Instant.now());
        run.touch();
    }

    @Transactional
    public void complete(UUID runId) {
        Run run = require(runId);
        run.setPhase(RunPhase.COMPLETED);
        run.setTerminatedAt(Instant.now());
        run.touch();
    }

    @Transactional
    public void fail(UUID runId, String message) {
        Run run = repo.findById(runId).orElse(null);
        if (run == null) return;
        run.setPhase(RunPhase.FAILED);
        run.setErrorMessage(message);
        run.setTerminatedAt(Instant.now());
        run.touch();
    }

    @Transactional
    public void recordReleaseStatuses(UUID runId, List<ReleaseStatus> statuses) {
        if (statuses == null) return;
        Run run = repo.findById(runId).orElse(null);
        if (run == null) return;
        try {
            run.setReleaseStatusJson(mapper.writeValueAsString(statuses));
            run.touch();
        } catch (JsonProcessingException e) {
            log.warn("Unable to serialize release statuses for run {}: {}", runId, e.getMessage());
        }
    }

    private Run require(UUID runId) {
        return repo.findById(runId).orElseThrow(() -> new RunNotFoundException(runId));
    }
}

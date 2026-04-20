package com.epsilonorigins.cate.orchestration;

import com.epsilonorigins.cate.config.CateProperties;
import com.epsilonorigins.cate.domain.Run;
import com.epsilonorigins.cate.domain.RunPhase;
import com.epsilonorigins.cate.domain.RunRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Transactional facade used by the REST controller. Creating or mutating a
 * run is a short DB operation; the slow work (provision/deploy/teardown) is
 * kicked off asynchronously by RunOrchestrator outside the transaction.
 */
@Service
public class RunService {

    private final RunRepository repo;
    private final RunOrchestrator orchestrator;
    private final ObjectMapper mapper;
    private final CateProperties props;

    public RunService(RunRepository repo, RunOrchestrator orchestrator, ObjectMapper mapper,
                      CateProperties props) {
        this.repo = repo;
        this.orchestrator = orchestrator;
        this.mapper = mapper;
        this.props = props;
    }

    @Transactional
    public Run create(RunSpec spec) {
        UUID id = UUID.randomUUID();
        long ttl = spec.ttlSeconds() > 0 ? spec.ttlSeconds() : props.run().ttlDefaultSeconds();
        Run run = new Run(id, spec.name(), serialize(spec), ttl);
        run.setHostNamespace(props.hostNamespacePrefix() + id);
        Run saved = repo.save(run);
        orchestrator.start(saved.getId());
        return saved;
    }

    @Transactional(readOnly = true)
    public Run get(UUID id) {
        return repo.findById(id).orElseThrow(() -> new RunNotFoundException(id));
    }

    @Transactional(readOnly = true)
    public Page<Run> list(Pageable pageable) {
        return repo.findAll(pageable);
    }

    @Transactional
    public Run requestTeardown(UUID id) {
        Run run = repo.findById(id).orElseThrow(() -> new RunNotFoundException(id));
        if (run.getPhase().isTerminal() || run.getPhase() == RunPhase.DESTROYING) {
            return run;
        }
        orchestrator.teardown(id);
        return run;
    }

    private String serialize(RunSpec spec) {
        try {
            return mapper.writeValueAsString(spec);
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException("Unable to serialize run spec", e);
        }
    }

    RunSpec deserialize(String json) {
        try {
            return mapper.readValue(json, RunSpec.class);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Stored run spec is not valid JSON", e);
        }
    }
}

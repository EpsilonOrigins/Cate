package com.epsilonorigins.cate.web;

import com.epsilonorigins.cate.domain.Run;
import com.epsilonorigins.cate.orchestration.RunService;
import com.epsilonorigins.cate.web.dto.CreateRunRequest;
import com.epsilonorigins.cate.web.dto.RunResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/runs")
public class RunController {

    private final RunService runs;
    private final ObjectMapper mapper;

    public RunController(RunService runs, ObjectMapper mapper) {
        this.runs = runs;
        this.mapper = mapper;
    }

    @PostMapping
    public ResponseEntity<RunResponse> create(@Valid @RequestBody CreateRunRequest request) {
        Run run = runs.create(request.toSpec());
        RunResponse body = RunResponse.from(run, mapper);
        return ResponseEntity.accepted().location(URI.create("/api/v1/runs/" + run.getId())).body(body);
    }

    @GetMapping("/{id}")
    public RunResponse get(@PathVariable UUID id) {
        return RunResponse.from(runs.get(id), mapper);
    }

    @GetMapping
    public Page<RunResponse> list(Pageable pageable) {
        return runs.list(pageable).map(r -> RunResponse.from(r, mapper));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<RunResponse> delete(@PathVariable UUID id) {
        Run run = runs.requestTeardown(id);
        return ResponseEntity.accepted().body(RunResponse.from(run, mapper));
    }
}

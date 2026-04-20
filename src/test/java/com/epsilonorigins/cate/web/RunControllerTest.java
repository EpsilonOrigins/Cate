package com.epsilonorigins.cate.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.epsilonorigins.cate.domain.Run;
import com.epsilonorigins.cate.domain.RunPhase;
import com.epsilonorigins.cate.orchestration.RunNotFoundException;
import com.epsilonorigins.cate.orchestration.RunService;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(RunController.class)
class RunControllerTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @MockBean RunService runs;

    @Test
    void createReturns202() throws Exception {
        UUID id = UUID.randomUUID();
        Run run = new Run(id, "demo", "{}", 60);
        when(runs.create(any())).thenReturn(run);

        String body = """
                {
                  "name": "demo",
                  "ttlSeconds": 60,
                  "releases": [{"name": "app", "chart": "c", "repo": "https://r"}]
                }""";

        mvc.perform(post("/api/v1/runs").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.id").value(id.toString()))
                .andExpect(jsonPath("$.phase").value(RunPhase.PENDING.name()));
    }

    @Test
    void getReturnsRun() throws Exception {
        UUID id = UUID.randomUUID();
        Run run = new Run(id, "demo", "{}", 60);
        run.setPhase(RunPhase.READY);
        when(runs.get(id)).thenReturn(run);

        mvc.perform(get("/api/v1/runs/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.phase").value("READY"));
    }

    @Test
    void getMissingReturns404() throws Exception {
        UUID id = UUID.randomUUID();
        when(runs.get(id)).thenThrow(new RunNotFoundException(id));

        mvc.perform(get("/api/v1/runs/" + id)).andExpect(status().isNotFound());
    }

    @Test
    void deleteReturns202() throws Exception {
        UUID id = UUID.randomUUID();
        Run run = new Run(id, "demo", "{}", 60);
        when(runs.requestTeardown(id)).thenReturn(run);

        mvc.perform(delete("/api/v1/runs/" + id)).andExpect(status().isAccepted());
    }

    @Test
    void validationRejectsEmptyReleases() throws Exception {
        String body = """
                {"name": "demo", "ttlSeconds": 60, "releases": []}""";
        mvc.perform(post("/api/v1/runs").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());
    }
}

package com.epsilonorigins.cate.domain;

import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RunRepository extends JpaRepository<Run, UUID> {

    Page<Run> findByPhase(RunPhase phase, Pageable pageable);

    List<Run> findByPhaseIn(List<RunPhase> phases);
}

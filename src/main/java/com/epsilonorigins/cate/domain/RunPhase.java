package com.epsilonorigins.cate.domain;

public enum RunPhase {
    PENDING,
    PROVISIONING,
    DEPLOYING,
    READY,
    DESTROYING,
    COMPLETED,
    FAILED;

    public boolean isTerminal() {
        return this == COMPLETED || this == FAILED;
    }

    public boolean isTransient() {
        return this == PROVISIONING || this == DEPLOYING || this == DESTROYING;
    }
}

package com.epsilonorigins.cate.deploy;

import com.epsilonorigins.cate.domain.ReleaseStatus;
import java.util.List;

public class DeploymentException extends RuntimeException {

    private final transient List<ReleaseStatus> releaseStatuses;

    public DeploymentException(String message, Throwable cause, List<ReleaseStatus> statuses) {
        super(message, cause);
        this.releaseStatuses = statuses;
    }

    public List<ReleaseStatus> getReleaseStatuses() {
        return releaseStatuses;
    }
}

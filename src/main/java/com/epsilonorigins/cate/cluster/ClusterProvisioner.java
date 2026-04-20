package com.epsilonorigins.cate.cluster;

import java.util.UUID;

public interface ClusterProvisioner {
    KubeConfigRef provision(UUID runId);
}

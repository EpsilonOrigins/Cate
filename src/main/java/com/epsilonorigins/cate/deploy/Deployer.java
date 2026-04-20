package com.epsilonorigins.cate.deploy;

import com.epsilonorigins.cate.cluster.KubeConfigRef;
import com.epsilonorigins.cate.domain.ReleaseStatus;
import com.epsilonorigins.cate.web.dto.HelmReleaseSpec;
import java.util.List;

public interface Deployer {
    List<ReleaseStatus> deploy(KubeConfigRef kubeConfig, List<HelmReleaseSpec> releases);
}

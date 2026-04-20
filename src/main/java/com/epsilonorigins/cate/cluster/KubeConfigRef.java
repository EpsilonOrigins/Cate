package com.epsilonorigins.cate.cluster;

/**
 * A kubeconfig pointing at a freshly-provisioned runtime cluster.
 *
 * @param yaml raw kubeconfig YAML with the server URL rewritten to an
 *             in-cluster DNS address so the Cate pod can reach it
 * @param serverUrl the in-cluster URL the kubeconfig targets
 * @param namespace host namespace where the vcluster runs (useful for teardown)
 */
public record KubeConfigRef(String yaml, String serverUrl, String namespace) {}

package com.orchestrator.consensus;

import io.etcd.jetcd.*;
import io.etcd.jetcd.lease.LeaseKeepAliveResponse;
import io.etcd.jetcd.options.PutOption;
import io.grpc.stub.StreamObserver;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Etcd-based Leader Election using leases.
 * 
 * Implements leader election for high availability.
 * Only the leader node actively schedules jobs.
 */
@Component
public class EtcdLeaderElection {
    
    private static final Logger logger = LoggerFactory.getLogger(EtcdLeaderElection.class);
    private static final String LEADER_KEY = "/orchestrator/leader";
    
    @Value("${etcd.endpoints:http://localhost:2379}")
    private String etcdEndpoints;
    
    @Value("${etcd.lease-ttl:10}")
    private long leaseTtlSeconds;
    
    @Value("${orchestrator.node-id:node-1}")
    private String nodeId;
    
    private Client etcdClient;
    private Lease leaseClient;
    private KV kvClient;
    private long leaseId;
    private CloseableClient keepAliveClient;
    
    private final AtomicBoolean isLeader = new AtomicBoolean(false);
    
    @PostConstruct
    public void init() {
        try {
            // Connect to Etcd cluster
            etcdClient = Client.builder()
                    .endpoints(etcdEndpoints.split(","))
                    .build();
            
            leaseClient = etcdClient.getLeaseClient();
            kvClient = etcdClient.getKVClient();
            
            // Start leader election
            electLeader();
            
            logger.info("Leader election initialized for node {}", nodeId);
        } catch (Exception e) {
            logger.error("Failed to initialize Etcd leader election", e);
            throw new RuntimeException(e);
        }
    }
    
    /**
     * Attempt to become the leader.
     */
    private void electLeader() throws ExecutionException, InterruptedException {
        // Create a lease
        leaseId = leaseClient.grant(leaseTtlSeconds).get().getID();
        
        // Try to put our node ID as leader with the lease
        ByteSequence key = ByteSequence.from(LEADER_KEY, StandardCharsets.UTF_8);
        ByteSequence value = ByteSequence.from(nodeId, StandardCharsets.UTF_8);
        
        PutOption option = PutOption.builder()
                .withLeaseId(leaseId)
                .withPrevKV()
                .build();
        
        kvClient.put(key, value, option).get();
        
        // Keep the lease alive
        keepAliveClient = leaseClient.keepAlive(leaseId, new StreamObserver<>() {
            @Override
            public void onNext(LeaseKeepAliveResponse response) {
                isLeader.set(true);
                logger.debug("Lease renewed, TTL: {}", response.getTTL());
            }
            
            @Override
            public void onError(Throwable t) {
                isLeader.set(false);
                logger.error("Lease keep-alive failed", t);
                // Attempt to re-elect
                CompletableFuture.runAsync(() -> {
                    try {
                        Thread.sleep(1000);
                        electLeader();
                    } catch (Exception e) {
                        logger.error("Re-election failed", e);
                    }
                });
            }
            
            @Override
            public void onCompleted() {
                isLeader.set(false);
                logger.info("Lease keep-alive completed");
            }
        });
        
        isLeader.set(true);
        logger.info("Node {} became leader with lease {}", nodeId, leaseId);
    }
    
    /**
     * Check if this node is the current leader.
     */
    public boolean isLeader() {
        return isLeader.get();
    }
    
    /**
     * Get the current leader's node ID.
     */
    public String getCurrentLeader() {
        try {
            ByteSequence key = ByteSequence.from(LEADER_KEY, StandardCharsets.UTF_8);
            var response = kvClient.get(key).get();
            
            if (response.getKvs().isEmpty()) {
                return null;
            }
            
            return response.getKvs().get(0).getValue().toString(StandardCharsets.UTF_8);
        } catch (Exception e) {
            logger.error("Failed to get current leader", e);
            return null;
        }
    }
    
    /**
     * Voluntarily step down as leader.
     */
    public void stepDown() {
        try {
            if (keepAliveClient != null) {
                keepAliveClient.close();
            }
            leaseClient.revoke(leaseId).get(5, TimeUnit.SECONDS);
            isLeader.set(false);
            logger.info("Node {} stepped down as leader", nodeId);
        } catch (Exception e) {
            logger.error("Failed to step down", e);
        }
    }
    
    @PreDestroy
    public void cleanup() {
        stepDown();
        if (etcdClient != null) {
            etcdClient.close();
        }
    }
}

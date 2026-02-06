package com.orchestrator.scheduler;

import com.orchestrator.model.Job;
import com.orchestrator.model.Worker;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentSkipListMap;

/**
 * Consistent Hashing implementation for job distribution.
 * 
 * Distributes jobs across workers evenly with minimal rebalancing
 * when nodes are added or removed.
 */
@Component
public class ConsistentHashRing {
    
    private static final int DEFAULT_REPLICAS = 150;
    
    private final int replicas;
    private final ConcurrentSkipListMap<Long, String> ring;
    private final ConcurrentHashMap<String, Worker> workers;
    
    public ConsistentHashRing() {
        this(DEFAULT_REPLICAS);
    }
    
    public ConsistentHashRing(int replicas) {
        this.replicas = replicas;
        this.ring = new ConcurrentSkipListMap<>();
        this.workers = new ConcurrentHashMap<>();
    }
    
    /**
     * Add a worker to the hash ring with virtual nodes.
     */
    public synchronized void addWorker(Worker worker) {
        workers.put(worker.getId(), worker);
        for (int i = 0; i < replicas; i++) {
            long hash = hash(worker.getId() + "-" + i);
            ring.put(hash, worker.getId());
        }
    }
    
    /**
     * Remove a worker from the hash ring.
     */
    public synchronized void removeWorker(String workerId) {
        workers.remove(workerId);
        for (int i = 0; i < replicas; i++) {
            long hash = hash(workerId + "-" + i);
            ring.remove(hash);
        }
    }
    
    /**
     * Get the worker responsible for a given job.
     * Uses consistent hashing to find the next node on the ring.
     */
    public Optional<Worker> getWorkerForJob(Job job) {
        if (ring.isEmpty()) {
            return Optional.empty();
        }
        
        long hash = hash(job.getId());
        
        // Find the first worker with hash >= job hash
        Map.Entry<Long, String> entry = ring.ceilingEntry(hash);
        
        // Wrap around to the first worker if needed
        if (entry == null) {
            entry = ring.firstEntry();
        }
        
        String workerId = entry.getValue();
        return Optional.ofNullable(workers.get(workerId));
    }
    
    /**
     * Get all active workers.
     */
    public Collection<Worker> getAllWorkers() {
        return Collections.unmodifiableCollection(workers.values());
    }
    
    /**
     * Get the number of active workers.
     */
    public int getWorkerCount() {
        return workers.size();
    }
    
    /**
     * Hash function using MD5 for consistent distribution.
     */
    private long hash(String key) {
        try {
            MessageDigest md = MessageDigest.getInstance("MD5");
            byte[] digest = md.digest(key.getBytes(StandardCharsets.UTF_8));
            return ((long) (digest[0] & 0xFF) << 24) |
                   ((long) (digest[1] & 0xFF) << 16) |
                   ((long) (digest[2] & 0xFF) << 8) |
                   ((long) (digest[3] & 0xFF));
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("MD5 algorithm not found", e);
        }
    }
}

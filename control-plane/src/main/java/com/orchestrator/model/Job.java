package com.orchestrator.model;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/**
 * Job model representing a unit of work to be executed.
 */
public class Job {
    
    private String id;
    private String name;
    private String image;
    private String[] command;
    private Map<String, String> environment;
    private ResourceRequirements resources;
    private JobStatus status;
    private String assignedWorker;
    private Instant createdAt;
    private Instant startedAt;
    private Instant completedAt;
    private int retryCount;
    private int maxRetries;
    
    public Job() {
        this.id = UUID.randomUUID().toString();
        this.createdAt = Instant.now();
        this.status = JobStatus.PENDING;
        this.retryCount = 0;
        this.maxRetries = 3;
    }
    
    // Getters and Setters
    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    
    public String getImage() { return image; }
    public void setImage(String image) { this.image = image; }
    
    public String[] getCommand() { return command; }
    public void setCommand(String[] command) { this.command = command; }
    
    public Map<String, String> getEnvironment() { return environment; }
    public void setEnvironment(Map<String, String> environment) { this.environment = environment; }
    
    public ResourceRequirements getResources() { return resources; }
    public void setResources(ResourceRequirements resources) { this.resources = resources; }
    
    public JobStatus getStatus() { return status; }
    public void setStatus(JobStatus status) { this.status = status; }
    
    public String getAssignedWorker() { return assignedWorker; }
    public void setAssignedWorker(String assignedWorker) { this.assignedWorker = assignedWorker; }
    
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    
    public Instant getStartedAt() { return startedAt; }
    public void setStartedAt(Instant startedAt) { this.startedAt = startedAt; }
    
    public Instant getCompletedAt() { return completedAt; }
    public void setCompletedAt(Instant completedAt) { this.completedAt = completedAt; }
    
    public int getRetryCount() { return retryCount; }
    public void setRetryCount(int retryCount) { this.retryCount = retryCount; }
    
    public int getMaxRetries() { return maxRetries; }
    public void setMaxRetries(int maxRetries) { this.maxRetries = maxRetries; }
}

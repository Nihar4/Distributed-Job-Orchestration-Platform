package com.orchestrator.model;

/**
 * Resource requirements for a job.
 */
public class ResourceRequirements {
    
    private long memoryBytes;
    private int cpuMillicores;
    private long diskBytes;
    
    public ResourceRequirements() {}
    
    public ResourceRequirements(long memoryBytes, int cpuMillicores, long diskBytes) {
        this.memoryBytes = memoryBytes;
        this.cpuMillicores = cpuMillicores;
        this.diskBytes = diskBytes;
    }
    
    public long getMemoryBytes() { return memoryBytes; }
    public void setMemoryBytes(long memoryBytes) { this.memoryBytes = memoryBytes; }
    
    public int getCpuMillicores() { return cpuMillicores; }
    public void setCpuMillicores(int cpuMillicores) { this.cpuMillicores = cpuMillicores; }
    
    public long getDiskBytes() { return diskBytes; }
    public void setDiskBytes(long diskBytes) { this.diskBytes = diskBytes; }
}

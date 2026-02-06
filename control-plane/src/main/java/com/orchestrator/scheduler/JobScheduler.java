package com.orchestrator.scheduler;

import com.orchestrator.consensus.EtcdLeaderElection;
import com.orchestrator.model.Job;
import com.orchestrator.model.JobStatus;
import com.orchestrator.model.Worker;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.Optional;
import java.util.concurrent.*;

/**
 * Job Scheduler Service
 * 
 * Responsible for scheduling jobs to workers using consistent hashing.
 * Only the leader node actively schedules jobs.
 */
@Service
public class JobScheduler {
    
    private static final Logger logger = LoggerFactory.getLogger(JobScheduler.class);
    
    private final ConsistentHashRing hashRing;
    private final EtcdLeaderElection leaderElection;
    private final BlockingQueue<Job> jobQueue;
    private final ConcurrentHashMap<String, Job> activeJobs;
    private final ExecutorService schedulerExecutor;
    
    // Metrics
    private final Counter jobsScheduledCounter;
    private final Counter jobsCompletedCounter;
    private final Timer schedulingLatencyTimer;
    
    public JobScheduler(ConsistentHashRing hashRing, 
                       EtcdLeaderElection leaderElection,
                       MeterRegistry meterRegistry) {
        this.hashRing = hashRing;
        this.leaderElection = leaderElection;
        this.jobQueue = new LinkedBlockingQueue<>(10000);
        this.activeJobs = new ConcurrentHashMap<>();
        this.schedulerExecutor = Executors.newFixedThreadPool(4);
        
        // Initialize metrics
        this.jobsScheduledCounter = Counter.builder("jobs_scheduled_total")
                .description("Total number of jobs scheduled")
                .register(meterRegistry);
        this.jobsCompletedCounter = Counter.builder("jobs_completed_total")
                .description("Total number of jobs completed")
                .register(meterRegistry);
        this.schedulingLatencyTimer = Timer.builder("job_scheduling_latency")
                .description("Time taken to schedule a job")
                .register(meterRegistry);
    }
    
    /**
     * Submit a job to the scheduling queue.
     */
    public CompletableFuture<Job> submitJob(Job job) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                job.setStatus(JobStatus.QUEUED);
                jobQueue.put(job);
                logger.info("Job {} queued for scheduling", job.getId());
                return job;
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new RuntimeException("Failed to queue job", e);
            }
        }, schedulerExecutor);
    }
    
    /**
     * Main scheduling loop - runs every 100ms on the leader node.
     */
    @Scheduled(fixedDelay = 100)
    public void scheduleJobs() {
        // Only the leader schedules jobs
        if (!leaderElection.isLeader()) {
            return;
        }
        
        Job job;
        while ((job = jobQueue.poll()) != null) {
            final Job jobToSchedule = job;
            
            schedulingLatencyTimer.record(() -> {
                scheduleJob(jobToSchedule);
            });
        }
    }
    
    /**
     * Schedule a single job to a worker.
     */
    private void scheduleJob(Job job) {
        Optional<Worker> workerOpt = hashRing.getWorkerForJob(job);
        
        if (workerOpt.isEmpty()) {
            logger.warn("No workers available for job {}, re-queuing", job.getId());
            job.setStatus(JobStatus.QUEUED);
            try {
                jobQueue.put(job);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            return;
        }
        
        Worker worker = workerOpt.get();
        job.setStatus(JobStatus.SCHEDULED);
        job.setAssignedWorker(worker.getId());
        activeJobs.put(job.getId(), job);
        
        // Dispatch job to worker via gRPC (handled by GrpcJobDispatcher)
        logger.info("Job {} scheduled to worker {}", job.getId(), worker.getId());
        jobsScheduledCounter.increment();
    }
    
    /**
     * Mark a job as completed.
     */
    public void completeJob(String jobId, boolean success) {
        Job job = activeJobs.remove(jobId);
        if (job != null) {
            job.setStatus(success ? JobStatus.COMPLETED : JobStatus.FAILED);
            jobsCompletedCounter.increment();
            logger.info("Job {} completed with status {}", jobId, job.getStatus());
        }
    }
    
    /**
     * Get the number of queued jobs.
     */
    public int getQueuedJobCount() {
        return jobQueue.size();
    }
    
    /**
     * Get the number of active jobs.
     */
    public int getActiveJobCount() {
        return activeJobs.size();
    }
}

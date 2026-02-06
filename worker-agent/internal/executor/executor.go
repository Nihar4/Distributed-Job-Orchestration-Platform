package executor

import (
	"context"
	"fmt"
	"log"
	"os/exec"
	"sync"
	"sync/atomic"
	"time"

	"worker-agent/internal/cgroups"
)

// Job represents a job to be executed
type Job struct {
	ID          string
	Image       string
	Command     []string
	Environment map[string]string
	Resources   ResourceRequirements
}

// ResourceRequirements defines resource limits for a job
type ResourceRequirements struct {
	MemoryBytes int64
	CPUQuota    int64
}

// JobResult represents the result of a job execution
type JobResult struct {
	JobID     string
	Success   bool
	ExitCode  int
	Output    string
	Error     string
	StartTime time.Time
	EndTime   time.Time
	Duration  time.Duration
}

// Executor handles job execution with resource isolation
type Executor struct {
	cgroupManager *cgroups.Manager
	maxConcurrent int
	activeJobs    sync.Map
	jobCount      int32
	draining      int32
	wg            sync.WaitGroup
	semaphore     chan struct{}
}

// NewExecutor creates a new job executor
func NewExecutor(cgroupManager *cgroups.Manager, maxConcurrent int) *Executor {
	return &Executor{
		cgroupManager: cgroupManager,
		maxConcurrent: maxConcurrent,
		semaphore:     make(chan struct{}, maxConcurrent),
	}
}

// Execute runs a job with resource isolation
func (e *Executor) Execute(ctx context.Context, job Job) (*JobResult, error) {
	// Check if draining
	if atomic.LoadInt32(&e.draining) == 1 {
		return nil, fmt.Errorf("executor is draining, not accepting new jobs")
	}

	// Acquire semaphore slot
	select {
	case e.semaphore <- struct{}{}:
		defer func() { <-e.semaphore }()
	case <-ctx.Done():
		return nil, ctx.Err()
	}

	e.wg.Add(1)
	defer e.wg.Done()

	atomic.AddInt32(&e.jobCount, 1)
	defer atomic.AddInt32(&e.jobCount, -1)

	result := &JobResult{
		JobID:     job.ID,
		StartTime: time.Now(),
	}

	log.Printf("Starting job %s: %v", job.ID, job.Command)

	// Create cgroup for job
	limits := cgroups.ResourceLimits{
		MemoryBytes: job.Resources.MemoryBytes,
		CPUQuota:    job.Resources.CPUQuota,
		MaxPIDs:     100,
	}

	cgroup, err := e.cgroupManager.CreateJobCgroup(job.ID, limits)
	if err != nil {
		result.Success = false
		result.Error = fmt.Sprintf("failed to create cgroup: %v", err)
		result.EndTime = time.Now()
		result.Duration = result.EndTime.Sub(result.StartTime)
		return result, nil
	}
	defer e.cgroupManager.RemoveJobCgroup(job.ID)

	// Store active job
	e.activeJobs.Store(job.ID, &job)
	defer e.activeJobs.Delete(job.ID)

	// Execute the job (simplified - in production would use containerd/runc)
	var cmd *exec.Cmd
	if len(job.Command) > 0 {
		cmd = exec.CommandContext(ctx, job.Command[0], job.Command[1:]...)
	} else {
		cmd = exec.CommandContext(ctx, "/bin/sh", "-c", "echo 'No command specified'")
	}

	// Set environment
	for k, v := range job.Environment {
		cmd.Env = append(cmd.Env, fmt.Sprintf("%s=%s", k, v))
	}

	// Start the process
	if err := cmd.Start(); err != nil {
		result.Success = false
		result.Error = fmt.Sprintf("failed to start process: %v", err)
		result.EndTime = time.Now()
		result.Duration = result.EndTime.Sub(result.StartTime)
		return result, nil
	}

	// Add process to cgroup
	if err := e.cgroupManager.AddProcess(job.ID, cmd.Process.Pid); err != nil {
		log.Printf("Warning: failed to add process to cgroup: %v", err)
	}

	_ = cgroup // Used for logging/debugging

	// Wait for process to complete
	if err := cmd.Wait(); err != nil {
		if exitErr, ok := err.(*exec.ExitError); ok {
			result.ExitCode = exitErr.ExitCode()
		}
		result.Success = false
		result.Error = err.Error()
	} else {
		result.Success = true
		result.ExitCode = 0
	}

	result.EndTime = time.Now()
	result.Duration = result.EndTime.Sub(result.StartTime)

	log.Printf("Job %s completed: success=%v, duration=%v", job.ID, result.Success, result.Duration)

	return result, nil
}

// Drain stops accepting new jobs and waits for active jobs to complete
func (e *Executor) Drain() {
	atomic.StoreInt32(&e.draining, 1)
	log.Printf("Draining executor, waiting for %d active jobs", atomic.LoadInt32(&e.jobCount))
	e.wg.Wait()
	log.Println("All jobs drained")
}

// GetActiveJobCount returns the number of currently running jobs
func (e *Executor) GetActiveJobCount() int {
	return int(atomic.LoadInt32(&e.jobCount))
}

// GetActiveJobs returns a list of active job IDs
func (e *Executor) GetActiveJobs() []string {
	var jobs []string
	e.activeJobs.Range(func(key, value interface{}) bool {
		jobs = append(jobs, key.(string))
		return true
	})
	return jobs
}

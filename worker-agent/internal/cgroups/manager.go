package cgroups

import (
	"fmt"
	"os"
	"path/filepath"
	"strconv"
	"sync"
)

const (
	cgroupBasePath = "/sys/fs/cgroup"
	cgroupPrefix   = "orchestrator"
)

// Manager handles cgroups v2 resource isolation for jobs
type Manager struct {
	workerID   string
	basePath   string
	activeJobs map[string]*JobCgroup
	mu         sync.RWMutex
}

// JobCgroup represents a cgroup for a single job
type JobCgroup struct {
	JobID       string
	Path        string
	MemoryLimit int64
	CPUQuota    int64
	PIDs        []int
}

// ResourceLimits defines the resource constraints for a job
type ResourceLimits struct {
	MemoryBytes int64 // Memory limit in bytes
	CPUQuota    int64 // CPU quota in microseconds per 100ms period
	MaxPIDs     int   // Maximum number of processes
}

// NewManager creates a new cgroups manager
func NewManager(workerID string) (*Manager, error) {
	basePath := filepath.Join(cgroupBasePath, cgroupPrefix, workerID)

	// Create worker cgroup directory
	if err := os.MkdirAll(basePath, 0755); err != nil {
		return nil, fmt.Errorf("failed to create cgroup directory: %w", err)
	}

	return &Manager{
		workerID:   workerID,
		basePath:   basePath,
		activeJobs: make(map[string]*JobCgroup),
	}, nil
}

// CreateJobCgroup creates a new cgroup for a job with resource limits
func (m *Manager) CreateJobCgroup(jobID string, limits ResourceLimits) (*JobCgroup, error) {
	m.mu.Lock()
	defer m.mu.Unlock()

	jobPath := filepath.Join(m.basePath, "job-"+jobID)

	// Create job cgroup directory
	if err := os.MkdirAll(jobPath, 0755); err != nil {
		return nil, fmt.Errorf("failed to create job cgroup: %w", err)
	}

	// Set memory limit
	if limits.MemoryBytes > 0 {
		memoryMax := filepath.Join(jobPath, "memory.max")
		if err := os.WriteFile(memoryMax, []byte(strconv.FormatInt(limits.MemoryBytes, 10)), 0644); err != nil {
			return nil, fmt.Errorf("failed to set memory limit: %w", err)
		}
	}

	// Set CPU quota (cpu.max format: "QUOTA PERIOD")
	if limits.CPUQuota > 0 {
		cpuMax := filepath.Join(jobPath, "cpu.max")
		cpuConfig := fmt.Sprintf("%d 100000", limits.CPUQuota) // quota per 100ms period
		if err := os.WriteFile(cpuMax, []byte(cpuConfig), 0644); err != nil {
			return nil, fmt.Errorf("failed to set CPU quota: %w", err)
		}
	}

	// Set PIDs limit
	if limits.MaxPIDs > 0 {
		pidsMax := filepath.Join(jobPath, "pids.max")
		if err := os.WriteFile(pidsMax, []byte(strconv.Itoa(limits.MaxPIDs)), 0644); err != nil {
			// PIDs controller might not be enabled, log and continue
			fmt.Printf("Warning: failed to set PIDs limit: %v\n", err)
		}
	}

	cgroup := &JobCgroup{
		JobID:       jobID,
		Path:        jobPath,
		MemoryLimit: limits.MemoryBytes,
		CPUQuota:    limits.CPUQuota,
		PIDs:        []int{},
	}

	m.activeJobs[jobID] = cgroup
	return cgroup, nil
}

// AddProcess adds a process to the job's cgroup
func (m *Manager) AddProcess(jobID string, pid int) error {
	m.mu.Lock()
	defer m.mu.Unlock()

	cgroup, exists := m.activeJobs[jobID]
	if !exists {
		return fmt.Errorf("job cgroup not found: %s", jobID)
	}

	procsFile := filepath.Join(cgroup.Path, "cgroup.procs")
	if err := os.WriteFile(procsFile, []byte(strconv.Itoa(pid)), 0644); err != nil {
		return fmt.Errorf("failed to add process to cgroup: %w", err)
	}

	cgroup.PIDs = append(cgroup.PIDs, pid)
	return nil
}

// RemoveJobCgroup removes a job's cgroup
func (m *Manager) RemoveJobCgroup(jobID string) error {
	m.mu.Lock()
	defer m.mu.Unlock()

	cgroup, exists := m.activeJobs[jobID]
	if !exists {
		return nil // Already removed
	}

	// Remove the cgroup directory
	if err := os.RemoveAll(cgroup.Path); err != nil {
		return fmt.Errorf("failed to remove job cgroup: %w", err)
	}

	delete(m.activeJobs, jobID)
	return nil
}

// GetJobStats returns resource usage stats for a job
func (m *Manager) GetJobStats(jobID string) (map[string]int64, error) {
	m.mu.RLock()
	defer m.mu.RUnlock()

	cgroup, exists := m.activeJobs[jobID]
	if !exists {
		return nil, fmt.Errorf("job cgroup not found: %s", jobID)
	}

	stats := make(map[string]int64)

	// Read memory usage
	memCurrent := filepath.Join(cgroup.Path, "memory.current")
	if data, err := os.ReadFile(memCurrent); err == nil {
		if val, err := strconv.ParseInt(string(data[:len(data)-1]), 10, 64); err == nil {
			stats["memory_bytes"] = val
		}
	}

	// Read CPU usage
	cpuStat := filepath.Join(cgroup.Path, "cpu.stat")
	if data, err := os.ReadFile(cpuStat); err == nil {
		// Parse cpu.stat format: "usage_usec X\n..."
		// Simplified parsing - in production would parse properly
		stats["cpu_usage_usec"] = 0
		_ = data
	}

	return stats, nil
}

// Cleanup removes all cgroups created by this manager
func (m *Manager) Cleanup() error {
	m.mu.Lock()
	defer m.mu.Unlock()

	for jobID := range m.activeJobs {
		m.RemoveJobCgroup(jobID)
	}

	// Remove worker base cgroup
	return os.RemoveAll(m.basePath)
}

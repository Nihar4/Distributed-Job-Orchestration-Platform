package com.orchestrator.model;

/**
 * Job status enum.
 */
public enum JobStatus {
    PENDING,
    QUEUED,
    SCHEDULED,
    RUNNING,
    COMPLETED,
    FAILED,
    CANCELLED
}

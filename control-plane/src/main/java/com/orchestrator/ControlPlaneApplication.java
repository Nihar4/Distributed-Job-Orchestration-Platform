package com.orchestrator;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Distributed Job Orchestration Platform - Control Plane
 * 
 * A fault-tolerant job scheduler using Etcd for consensus
 * and consistent hashing for job distribution.
 */
@SpringBootApplication
@EnableScheduling
public class ControlPlaneApplication {
    
    public static void main(String[] args) {
        SpringApplication.run(ControlPlaneApplication.class, args);
    }
}

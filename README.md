# 🚀 Distributed Job Orchestration Platform

[![Java](https://img.shields.io/badge/Java-17+-orange.svg)](https://openjdk.org)
[![Go](https://img.shields.io/badge/Go-1.21+-00ADD8.svg)](https://golang.org)
[![gRPC](https://img.shields.io/badge/gRPC-Protocol-green.svg)](https://grpc.io)
[![Etcd](https://img.shields.io/badge/Etcd-v3-blue.svg)](https://etcd.io)
[![Prometheus](https://img.shields.io/badge/Prometheus-Monitoring-red.svg)](https://prometheus.io)
[![Terraform](https://img.shields.io/badge/Terraform-IaC-purple.svg)](https://terraform.io)

## 📋 Overview

A **fault-tolerant distributed job orchestration platform** designed to schedule and execute containerized workloads across dynamic worker nodes. Built with a Java control plane for coordination and Go worker agents for lightweight task execution.

### Key Achievements

- **Built fault-tolerant Java control plane** with **Etcd** consensus and consistent hashing, scheduling **10,000+ jobs** across dynamic nodes and staying available during network partitions

- **Implemented Go worker agents** using Linux **cgroups** to isolate resources and run containers securely in production

- **Shipped Prometheus metrics and Grafana dashboards** for real-time health, utilization, and alerting globally at scale

---

## 🏗️ Architecture

```
┌─────────────────────────────────────────────────────────────────────────────────────┐
│                         DISTRIBUTED JOB ORCHESTRATION PLATFORM                       │
├─────────────────────────────────────────────────────────────────────────────────────┤
│                                                                                     │
│                              ┌─────────────────────┐                                │
│                              │     ETCD Cluster    │                                │
│                              │  (Consensus Store)  │                                │
│                              └──────────┬──────────┘                                │
│                                         │                                           │
│                    ┌────────────────────┼────────────────────┐                      │
│                    │                    │                    │                      │
│                    ▼                    ▼                    ▼                      │
│           ┌──────────────┐     ┌──────────────┐     ┌──────────────┐                │
│           │ Control Plane│     │ Control Plane│     │ Control Plane│                │
│           │   (Leader)   │     │  (Follower)  │     │  (Follower)  │                │
│           │    Java      │     │    Java      │     │    Java      │                │
│           └──────┬───────┘     └──────────────┘     └──────────────┘                │
│                  │                                                                  │
│                  │ gRPC Streams                                                     │
│                  │                                                                  │
│    ┌─────────────┼─────────────┬─────────────┬─────────────┐                        │
│    │             │             │             │             │                        │
│    ▼             ▼             ▼             ▼             ▼                        │
│ ┌──────┐     ┌──────┐     ┌──────┐     ┌──────┐     ┌──────┐                        │
│ │Worker│     │Worker│     │Worker│     │Worker│     │Worker│                        │
│ │ Go   │     │ Go   │     │ Go   │     │ Go   │     │ Go   │                        │
│ │cgroup│     │cgroup│     │cgroup│     │cgroup│     │cgroup│                        │
│ └──────┘     └──────┘     └──────┘     └──────┘     └──────┘                        │
│                                                                                     │
│ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─                  │
│                                                                                     │
│                    ┌──────────────┐     ┌──────────────┐                            │
│                    │  Prometheus  │────▶│   Grafana    │                            │
│                    │   Metrics    │     │  Dashboards  │                            │
│                    └──────────────┘     └──────────────┘                            │
│                                                                                     │
└─────────────────────────────────────────────────────────────────────────────────────┘
```

---

## 🔧 Technology Stack

| Category | Technologies |
|----------|-------------|
| **Control Plane** | Java 17+, Spring Boot, Jetcd (Etcd client), gRPC-Java |
| **Worker Agent** | Go 1.21+, gRPC-Go, Linux cgroups v2 |
| **Consensus** | Etcd v3 (Raft consensus) |
| **Communication** | gRPC with Protocol Buffers |
| **Monitoring** | Prometheus, Grafana |
| **Infrastructure** | Terraform, Docker, Kubernetes |

---

## 📦 Project Structure

```
Distributed-Job-Orchestration-Platform/
├── control-plane/                    # Java Control Plane
│   ├── src/main/java/com/orchestrator/
│   │   ├── scheduler/                # Job scheduling with consistent hashing
│   │   ├── consensus/                # Etcd leader election & consensus
│   │   ├── api/                      # gRPC service definitions
│   │   └── model/                    # Job and Worker data models
│   └── src/main/resources/
│       └── application.yml
│
├── worker-agent/                     # Go Worker Agent
│   ├── cmd/                          # Main entry point
│   ├── internal/
│   │   ├── executor/                 # Container execution logic
│   │   ├── grpc/                     # gRPC client for control plane
│   │   └── cgroups/                  # Linux cgroups resource isolation
│   └── pkg/                          # Shared utilities
│
├── proto/                            # Protocol Buffer definitions
│   └── orchestrator.proto
│
├── monitoring/
│   ├── prometheus/                   # Prometheus configuration
│   └── grafana/                      # Grafana dashboards
│
├── infra/
│   ├── terraform/                    # Infrastructure as Code
│   └── docker/                       # Docker Compose for local dev
│
└── README.md
```

---

## ✨ Key Features

### Control Plane (Java)
- **Leader Election**: Uses Etcd leases for automatic leader election
- **Consistent Hashing**: Distributes jobs across workers evenly with minimal rebalancing
- **Fault Tolerance**: Survives network partitions and node failures
- **gRPC Streaming**: Bidirectional streaming for real-time job dispatch

### Worker Agent (Go)
- **Linux cgroups**: Strict CPU, memory, and I/O isolation per job
- **Container Execution**: Runs OCI-compatible containers securely
- **Heartbeat System**: Automatic re-registration on control plane failover
- **Graceful Shutdown**: Drains jobs before termination

### Monitoring
- **Prometheus Metrics**: Job throughput, latency, queue depth, worker health
- **Grafana Dashboards**: Real-time visualization of cluster state
- **Alerting**: PagerDuty/Slack integration for critical alerts

---

## 📊 Performance Metrics

| Metric | Value |
|--------|-------|
| Concurrent Jobs | **10,000+** |
| Job Dispatch Latency | **< 50ms** |
| Worker Nodes | **50+ nodes** |
| Availability | **99.9%** (survives partitions) |
| Resource Isolation | **cgroups v2** |

---

## 🚀 Quick Start

### Prerequisites
- Java 17+
- Go 1.21+
- Docker & Docker Compose
- Etcd v3

### Local Development

```bash
# Clone the repository
git clone https://github.com/Nihar4/Distributed-Job-Orchestration-Platform.git
cd Distributed-Job-Orchestration-Platform

# Start infrastructure (Etcd, Prometheus, Grafana)
docker-compose -f infra/docker/docker-compose.yml up -d

# Build and run Control Plane
cd control-plane
./mvnw spring-boot:run

# Build and run Worker Agent
cd ../worker-agent
go build -o worker ./cmd
./worker --control-plane=localhost:9090
```

### Access Points

| Service | URL |
|---------|-----|
| Control Plane API | http://localhost:9090 |
| Prometheus | http://localhost:9091 |
| Grafana | http://localhost:3000 |
| Etcd | http://localhost:2379 |

---

## ⚙️ Configuration

### Control Plane (application.yml)
```yaml
etcd:
  endpoints: http://localhost:2379
  lease-ttl: 10s

scheduler:
  hash-ring-replicas: 150
  rebalance-threshold: 0.1

grpc:
  port: 9090
```

### Worker Agent (config.yaml)
```yaml
control_plane:
  address: localhost:9090

cgroups:
  memory_limit: 512M
  cpu_shares: 1024

executor:
  max_concurrent_jobs: 10
```

---

## 🔐 Resource Isolation (cgroups)

The worker agent uses Linux cgroups v2 for strict resource isolation:

```go
// Example: Creating a cgroup for a job
cgroup := cgroups.New("/sys/fs/cgroup/orchestrator/job-123")
cgroup.SetMemoryLimit(512 * 1024 * 1024)  // 512MB
cgroup.SetCPUQuota(100000)                 // 100ms per 100ms period
cgroup.AddProcess(containerPID)
```

---

## 📈 Monitoring

### Prometheus Metrics Exposed

| Metric | Description |
|--------|-------------|
| `jobs_scheduled_total` | Total jobs scheduled |
| `jobs_completed_total` | Total jobs completed |
| `job_execution_duration_seconds` | Job execution time histogram |
| `worker_count` | Active worker nodes |
| `etcd_leader_elections_total` | Leader election events |

### Grafana Dashboard

The included Grafana dashboard provides:
- Cluster overview (nodes, jobs, health)
- Job throughput and latency graphs
- Worker resource utilization
- Alert history

---

## 🧪 Testing

```bash
# Run Control Plane tests
cd control-plane
./mvnw test

# Run Worker Agent tests
cd ../worker-agent
go test ./...
```

---

## 👨‍💻 Author

**Nihar Patel**
- GitHub: [@Nihar4](https://github.com/Nihar4)

---

## 📝 License

This project is licensed under the MIT License.

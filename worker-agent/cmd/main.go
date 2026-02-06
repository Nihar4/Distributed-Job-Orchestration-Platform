package main

import (
	"context"
	"flag"
	"log"
	"os"
	"os/signal"
	"syscall"

	"worker-agent/internal/cgroups"
	"worker-agent/internal/executor"
	"worker-agent/internal/grpc"
)

func main() {
	// Parse command line flags
	controlPlane := flag.String("control-plane", "localhost:9090", "Control plane address")
	workerID := flag.String("worker-id", "", "Worker ID (auto-generated if empty)")
	maxConcurrent := flag.Int("max-concurrent", 10, "Maximum concurrent jobs")
	flag.Parse()

	// Generate worker ID if not provided
	if *workerID == "" {
		hostname, _ := os.Hostname()
		*workerID = hostname
	}

	log.Printf("Starting worker agent: %s", *workerID)
	log.Printf("Control plane: %s", *controlPlane)
	log.Printf("Max concurrent jobs: %d", *maxConcurrent)

	// Initialize cgroups manager
	cgroupManager, err := cgroups.NewManager(*workerID)
	if err != nil {
		log.Fatalf("Failed to initialize cgroups: %v", err)
	}
	defer cgroupManager.Cleanup()

	// Initialize job executor
	jobExecutor := executor.NewExecutor(cgroupManager, *maxConcurrent)

	// Initialize gRPC client to control plane
	grpcClient, err := grpc.NewClient(*controlPlane, *workerID, jobExecutor)
	if err != nil {
		log.Fatalf("Failed to connect to control plane: %v", err)
	}
	defer grpcClient.Close()

	// Start the worker
	ctx, cancel := context.WithCancel(context.Background())
	defer cancel()

	// Handle graceful shutdown
	sigChan := make(chan os.Signal, 1)
	signal.Notify(sigChan, syscall.SIGINT, syscall.SIGTERM)

	go func() {
		<-sigChan
		log.Println("Received shutdown signal, draining jobs...")
		jobExecutor.Drain()
		cancel()
	}()

	// Register with control plane and start receiving jobs
	if err := grpcClient.Register(ctx); err != nil {
		log.Fatalf("Failed to register with control plane: %v", err)
	}

	// Start job stream
	if err := grpcClient.StartJobStream(ctx); err != nil {
		log.Printf("Job stream ended: %v", err)
	}

	log.Println("Worker agent shutdown complete")
}

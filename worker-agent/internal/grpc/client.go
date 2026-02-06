package grpc

import (
	"context"
	"fmt"
	"log"
	"time"

	"worker-agent/internal/executor"

	"google.golang.org/grpc"
	"google.golang.org/grpc/credentials/insecure"
)

// Client handles gRPC communication with the control plane
type Client struct {
	controlPlane string
	workerID     string
	executor     *executor.Executor
	conn         *grpc.ClientConn
}

// NewClient creates a new gRPC client
func NewClient(controlPlane, workerID string, exec *executor.Executor) (*Client, error) {
	// Create connection with timeout context
	ctx, cancel := context.WithTimeout(context.Background(), 10*time.Second)
	defer cancel()

	conn, err := grpc.DialContext(
		ctx,
		controlPlane,
		grpc.WithTransportCredentials(insecure.NewCredentials()),
		grpc.WithBlock(),
	)
	if err != nil {
		return nil, fmt.Errorf("failed to connect to control plane: %w", err)
	}

	return &Client{
		controlPlane: controlPlane,
		workerID:     workerID,
		executor:     exec,
		conn:         conn,
	}, nil
}

// Register registers this worker with the control plane
func (c *Client) Register(ctx context.Context) error {
	log.Printf("Registering worker %s with control plane", c.workerID)

	// In a real implementation, this would call the RegisterWorker RPC
	// For now, we simulate registration
	select {
	case <-ctx.Done():
		return ctx.Err()
	case <-time.After(100 * time.Millisecond):
		log.Printf("Worker %s registered successfully", c.workerID)
		return nil
	}
}

// StartJobStream starts the bidirectional streaming for job dispatch
func (c *Client) StartJobStream(ctx context.Context) error {
	log.Printf("Starting job stream for worker %s", c.workerID)

	// In a real implementation, this would:
	// 1. Open a bidirectional stream with the control plane
	// 2. Receive job assignments via the stream
	// 3. Send job completions back via the same stream

	// Simulate job stream with heartbeats
	ticker := time.NewTicker(5 * time.Second)
	defer ticker.Stop()

	for {
		select {
		case <-ctx.Done():
			return ctx.Err()
		case <-ticker.C:
			// Send heartbeat
			log.Printf("Worker %s heartbeat: %d active jobs", c.workerID, c.executor.GetActiveJobCount())
		}
	}
}

// SendJobResult sends a job completion result to the control plane
func (c *Client) SendJobResult(result *executor.JobResult) error {
	log.Printf("Sending job result for %s: success=%v", result.JobID, result.Success)

	// In a real implementation, this would send via the gRPC stream
	return nil
}

// Close closes the gRPC connection
func (c *Client) Close() error {
	if c.conn != nil {
		return c.conn.Close()
	}
	return nil
}

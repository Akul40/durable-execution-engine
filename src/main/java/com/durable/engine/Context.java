package com.durable.engine;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Context for a durable workflow execution.
 * Tracks workflow ID and sequence numbers for step identification.
 */
public class Context {
    private final String workflowId;
    private final AtomicInteger sequenceCounter;
    
    public Context(String workflowId) {
        this.workflowId = workflowId;
        this.sequenceCounter = new AtomicInteger(0);
    }
    
    public Context() {
        this(UUID.randomUUID().toString());
    }
    
    public String getWorkflowId() {
        return workflowId;
    }
    
    /**
     * Generates the next sequence number for step tracking.
     * This ensures unique identification even when steps share the same ID.
     */
    public int nextSequence() {
        return sequenceCounter.incrementAndGet();
    }
    
    /**
     * Creates a step key combining step ID and sequence number.
     * This allows the same step ID to be used multiple times (e.g., in loops).
     */
    public String createStepKey(String stepId, int sequence) {
        return stepId + ":" + sequence;
    }
}


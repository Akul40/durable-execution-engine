package com.durable.engine;

/**
 * Represents the result of a step execution stored in the database.
 */
public class StepResult {
    private final String workflowId;
    private final String stepKey;
    private final int sequence;
    private final String status;
    private final String serializedOutput;
    private final String error;
    
    public StepResult(String workflowId, String stepKey, int sequence, 
                     String status, String serializedOutput, String error) {
        this.workflowId = workflowId;
        this.stepKey = stepKey;
        this.sequence = sequence;
        this.status = status;
        this.serializedOutput = serializedOutput;
        this.error = error;
    }
    
    public String getWorkflowId() {
        return workflowId;
    }
    
    public String getStepKey() {
        return stepKey;
    }
    
    public int getSequence() {
        return sequence;
    }
    
    public String getStatus() {
        return status;
    }
    
    public String getSerializedOutput() {
        return serializedOutput;
    }
    
    public String getError() {
        return error;
    }
    
    public boolean isCompleted() {
        return "COMPLETED".equals(status);
    }
    
    public boolean isFailed() {
        return "FAILED".equals(status);
    }
}


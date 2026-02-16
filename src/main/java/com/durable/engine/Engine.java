package com.durable.engine;

import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.function.Supplier;

/**
 * Core Durable Execution Engine.
 * Provides the step primitive and workflow execution capabilities.
 */
public class Engine {
    private final PersistenceLayer persistence;
    
    public Engine() {
        this.persistence = new PersistenceLayer();
    }
    
    /**
     * Executes a step with durability guarantees (automatic step ID generation).
     * Uses stack trace inspection to automatically generate a unique step ID.
     * 
     * @param ctx The workflow context
     * @param fn The function to execute
     * @return The result of the step execution
     * @throws StepExecutionException if the step fails
     */
    public <T> T step(Context ctx, Supplier<T> fn) {
        String stepId = generateStepId();
        return step(ctx, stepId, fn);
    }
    
    /**
     * Executes a step with durability guarantees.
     * 
     * If the step has been executed before (memoized), returns the cached result.
     * Otherwise, executes the step function and persists the result.
     * 
     * @param ctx The workflow context
     * @param stepId The identifier for this step
     * @param fn The function to execute
     * @return The result of the step execution
     * @throws StepExecutionException if the step fails
     */
    public <T> T step(Context ctx, String stepId, Supplier<T> fn) {
        // Generate sequence number for this step invocation
        int sequence = ctx.nextSequence();
        String stepKey = ctx.createStepKey(stepId, sequence);
        
        // Check if step was already completed (memoization)
        Optional<StepResult> cached = persistence.getStepResult(
            ctx.getWorkflowId(), stepKey, sequence);
        
        if (cached.isPresent() && cached.get().isCompleted()) {
            // Return cached result
            String output = cached.get().getSerializedOutput();
            if (output == null || output.isEmpty()) {
                return null;
            }
            // Deserialize based on return type
            @SuppressWarnings("unchecked")
            T result = (T) PersistenceLayer.deserialize(output, Object.class);
            return result;
        }
        
        if (cached.isPresent() && cached.get().isFailed()) {
            // Previous execution failed - rethrow the error
            String error = cached.get().getError();
            throw new StepExecutionException("Step failed: " + error);
        }
        
        // Execute the step
        T result = null;
        String error = null;
        try {
            // Mark as IN_PROGRESS to handle zombie step problem
            persistence.saveStepResult(
                ctx.getWorkflowId(), stepId, sequence, 
                "IN_PROGRESS", null, null);
            
            result = fn.get();
            
            // Serialize and persist the result
            String serialized = PersistenceLayer.serialize(result);
            persistence.saveStepResult(
                ctx.getWorkflowId(), stepId, sequence,
                "COMPLETED", serialized, null);
            
            return result;
        } catch (Exception e) {
            error = e.getMessage();
            // Persist the failure
            persistence.saveStepResult(
                ctx.getWorkflowId(), stepId, sequence,
                "FAILED", null, error);
            throw new StepExecutionException("Step execution failed: " + error, e);
        }
    }
    
    /**
     * Executes multiple steps concurrently.
     * All steps must complete successfully, or the workflow fails.
     * 
     * @param ctx The workflow context
     * @param steps Array of step definitions (id and function)
     * @return Array of results in the same order as input
     */
    @SafeVarargs
    public final <T> T[] parallel(Context ctx, StepDefinition<T>... steps) {
        @SuppressWarnings("unchecked")
        CompletableFuture<T>[] futures = new CompletableFuture[steps.length];
        
        // Start all steps concurrently
        for (int i = 0; i < steps.length; i++) {
            final int index = i;
            final StepDefinition<T> stepDef = steps[i];
            futures[i] = CompletableFuture.supplyAsync(() -> 
                step(ctx, stepDef.getId(), stepDef.getFunction()));
        }
        
        // Wait for all to complete
        try {
            CompletableFuture.allOf(futures).join();
            
            @SuppressWarnings("unchecked")
            T[] results = (T[]) new Object[steps.length];
            for (int i = 0; i < futures.length; i++) {
                results[i] = futures[i].get();
            }
            return results;
        } catch (InterruptedException | ExecutionException e) {
            throw new StepExecutionException("Parallel step execution failed", e);
        }
    }
    
    /**
     * Generates an automatic step ID by inspecting the stack trace.
     * This allows users to omit manual step IDs.
     * 
     * @return A unique step ID based on the calling method
     */
    private String generateStepId() {
        StackTraceElement[] stack = Thread.currentThread().getStackTrace();
        // Skip: [0] = getStackTrace, [1] = generateStepId, [2] = step, [3] = caller
        if (stack.length > 3) {
            StackTraceElement caller = stack[3];
            String className = caller.getClassName();
            String methodName = caller.getMethodName();
            int lineNumber = caller.getLineNumber();
            // Extract simple class name
            String simpleClassName = className.substring(className.lastIndexOf('.') + 1);
            return simpleClassName + "." + methodName + ":" + lineNumber;
        }
        // Fallback to timestamp-based ID
        return "step_" + System.currentTimeMillis();
    }
    
    /**
     * Functional interface for callables that throw exceptions.
     */
    @FunctionalInterface
    public interface CallableWithException<T> {
        T call() throws Exception;
    }
    
    /**
     * Represents a step definition for parallel execution.
     */
    public static class StepDefinition<T> {
        private final String id;
        private final Supplier<T> function;
        
        public StepDefinition(String id, Supplier<T> function) {
            this.id = id;
            this.function = function;
        }
        
        public String getId() {
            return id;
        }
        
        public Supplier<T> getFunction() {
            return function;
        }
    }
}


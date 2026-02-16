package com.durable.main;

import com.durable.engine.Context;
import com.durable.engine.Engine;
import com.durable.examples.onboarding.EmployeeOnboardingWorkflow;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.UUID;

/**
 * CLI Application for demonstrating the Durable Execution Engine.
 * 
 * Features:
 * - Start a workflow
 * - Simulate crashes at specific points
 * - Resume workflows after crashes
 */
public class App {
    private static final String WORKFLOW_ID_FILE = "workflow_id.txt";
    
    public static void main(String[] args) {
        System.out.println("╔══════════════════════════════════════════════════════════╗");
        System.out.println("║     Durable Execution Engine - CLI Demo                 ║");
        System.out.println("╚══════════════════════════════════════════════════════════╝");
        System.out.println();
        
        Engine engine = new Engine();
        Context ctx = loadOrCreateContext();
        
        System.out.println("Current Workflow ID: " + ctx.getWorkflowId());
        System.out.println();
        
        EmployeeOnboardingWorkflow workflow = new EmployeeOnboardingWorkflow(engine, ctx);
        
        try {
            BufferedReader reader = new BufferedReader(new InputStreamReader(System.in));
            
            System.out.println("Options:");
            System.out.println("  1. Run complete workflow");
            System.out.println("  2. Simulate crash after Step 1");
            System.out.println("  3. Simulate crash after Step 2 & 3");
            System.out.println("  4. Resume workflow (if interrupted)");
            System.out.println("  5. Exit");
            System.out.println();
            System.out.print("Enter choice (1-5): ");
            
            String choice = reader.readLine();
            if (choice == null || choice.trim().isEmpty()) {
                System.out.println("No input provided. Running complete workflow...");
                choice = "1";
            }
            
            switch (choice.trim()) {
                case "1":
                    runCompleteWorkflow(workflow);
                    break;
                case "2":
                    simulateCrashAfterStep1(workflow);
                    break;
                case "3":
                    simulateCrashAfterStep2(workflow);
                    break;
                case "4":
                    resumeWorkflow(workflow);
                    break;
                case "5":
                    System.out.println("Exiting...");
                    System.exit(0);
                    break;
                default:
                    System.out.println("Invalid choice. Running complete workflow...");
                    runCompleteWorkflow(workflow);
            }
            
        } catch (Exception e) {
            System.err.println("Error: " + e.getMessage());
            e.printStackTrace();
            System.exit(1);
        }
    }
    
    /**
     * Runs the complete workflow without interruption.
     */
    private static void runCompleteWorkflow(EmployeeOnboardingWorkflow workflow) {
        System.out.println("\n>>> Running Complete Workflow <<<\n");
        workflow.execute("John Doe", "john.doe@example.com");
    }
    
    /**
     * Simulates a crash after Step 1.
     * The workflow can be resumed later, and Step 1 will be skipped.
     */
    private static void simulateCrashAfterStep1(EmployeeOnboardingWorkflow workflow) {
        System.out.println("\n>>> Simulating Crash After Step 1 <<<\n");
        
        // Create a custom workflow that stops after step 1
        Engine engine = new Engine();
        Context ctx = loadOrCreateContext();
        
        try {
            // Step 1
            String employeeId = engine.step(ctx, "create_record", () -> {
                System.out.println("[Step 1] Creating employee record...");
                try {
                    Thread.sleep(500);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                String id = "EMP-" + System.currentTimeMillis();
                System.out.println("✓ Employee record created: " + id);
                return id;
            });
            
            System.out.println("\n>>> CRASH SIMULATED <<<");
            System.out.println("Workflow interrupted. Step 1 completed and persisted.");
            System.out.println("Run option 4 to resume - Step 1 will be skipped.");
            System.exit(0);
            
        } catch (Exception e) {
            System.err.println("Error: " + e.getMessage());
        }
    }
    
    /**
     * Simulates a crash after Step 2 & 3.
     */
    private static void simulateCrashAfterStep2(EmployeeOnboardingWorkflow workflow) {
        System.out.println("\n>>> Simulating Crash After Step 2 & 3 <<<\n");
        
        Engine engine = new Engine();
        Context ctx = loadOrCreateContext();
        
        try {
            // Step 1
            engine.step(ctx, "create_record", () -> {
                System.out.println("[Step 1] Creating employee record...");
                try {
                    Thread.sleep(500);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                return "EMP-" + System.currentTimeMillis();
            });
            
            // Step 2 & 3
            engine.parallel(ctx,
                new Engine.StepDefinition<>("provision_laptop", () -> {
                    System.out.println("[Step 2] Provisioning laptop...");
                    try {
                        Thread.sleep(1000);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                    return "LAPTOP-12345";
                }),
                new Engine.StepDefinition<>("provision_access", () -> {
                    System.out.println("[Step 3] Provisioning access...");
                    try {
                        Thread.sleep(1200);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                    return "ACCESS-GRANTED";
                })
            );
            
            System.out.println("\n>>> CRASH SIMULATED <<<");
            System.out.println("Workflow interrupted. Steps 1-3 completed and persisted.");
            System.out.println("Run option 4 to resume - Steps 1-3 will be skipped.");
            System.exit(0);
            
        } catch (Exception e) {
            System.err.println("Error: " + e.getMessage());
        }
    }
    
    /**
     * Resumes a workflow that was previously interrupted.
     * Completed steps will be skipped automatically.
     */
    private static void resumeWorkflow(EmployeeOnboardingWorkflow workflow) {
        System.out.println("\n>>> Resuming Workflow <<<");
        System.out.println("Note: Previously completed steps will be skipped.\n");
        
        try {
            workflow.execute("John Doe", "john.doe@example.com");
            System.out.println("\n✓ Workflow resumed and completed successfully!");
        } catch (Exception e) {
            System.err.println("Failed to resume workflow: " + e.getMessage());
        }
    }
    
    /**
     * Loads an existing workflow context or creates a new one.
     * This allows resuming workflows across application restarts.
     */
    private static Context loadOrCreateContext() {
        try {
            java.nio.file.Path path = java.nio.file.Paths.get(WORKFLOW_ID_FILE);
            if (java.nio.file.Files.exists(path)) {
                String workflowId = java.nio.file.Files.readAllLines(path).get(0);
                System.out.println("Resuming workflow: " + workflowId);
                return new Context(workflowId);
            }
        } catch (Exception e) {
            // If file doesn't exist or can't be read, create new context
        }
        
        Context ctx = new Context();
        try {
            java.nio.file.Files.write(
                java.nio.file.Paths.get(WORKFLOW_ID_FILE),
                ctx.getWorkflowId().getBytes()
            );
        } catch (Exception e) {
            System.err.println("Warning: Could not save workflow ID: " + e.getMessage());
        }
        
        return ctx;
    }
}


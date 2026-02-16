package com.durable.examples.onboarding;

import com.durable.engine.Context;
import com.durable.engine.Engine;
import com.durable.engine.StepExecutionException;

import java.util.Arrays;
import java.util.List;

/**
 * Employee Onboarding Workflow Example
 * 
 * Demonstrates:
 * - Sequential steps (Create Record, Send Welcome Email)
 * - Parallel steps (Provision Laptop & Access)
 * - Durability (can be interrupted and resumed)
 */
public class EmployeeOnboardingWorkflow {
    private final Engine engine;
    private final Context ctx;
    
    public EmployeeOnboardingWorkflow(Engine engine, Context ctx) {
        this.engine = engine;
        this.ctx = ctx;
    }
    
    /**
     * Executes the complete onboarding workflow.
     */
    public OnboardingResult execute(String employeeName, String email) {
        System.out.println("=== Starting Employee Onboarding Workflow ===");
        System.out.println("Workflow ID: " + ctx.getWorkflowId());
        System.out.println("Employee: " + employeeName);
        System.out.println();
        
        try {
            // Step 1: Create Record (Sequential)
            System.out.println("[Step 1] Creating employee record...");
            String employeeId = engine.step(ctx, "create_record", () -> {
                // Simulate API call or DB write
                try {
                    Thread.sleep(500);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new RuntimeException(e);
                }
                return "EMP-" + System.currentTimeMillis();
            });
            System.out.println("✓ Employee record created: " + employeeId);
            System.out.println();
            
            // Step 2 & 3: Provision Laptop & Access (Parallel)
            System.out.println("[Step 2 & 3] Provisioning laptop and access in parallel...");
            Object[] results = engine.parallel(ctx,
                new Engine.StepDefinition<>("provision_laptop", () -> {
                    System.out.println("  → Provisioning laptop...");
                    try {
                        Thread.sleep(1000);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        throw new RuntimeException(e);
                    }
                    return "LAPTOP-12345";
                }),
                new Engine.StepDefinition<>("provision_access", () -> {
                    System.out.println("  → Provisioning access...");
                    try {
                        Thread.sleep(1200);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        throw new RuntimeException(e);
                    }
                    return "ACCESS-GRANTED";
                })
            );
            String laptopId = (String) results[0];
            String accessStatus = (String) results[1];
            System.out.println("✓ Laptop provisioned: " + laptopId);
            System.out.println("✓ Access provisioned: " + accessStatus);
            System.out.println();
            
            // Step 4: Send Welcome Email (Sequential)
            System.out.println("[Step 4] Sending welcome email...");
            String emailStatus = engine.step(ctx, "send_welcome_email", () -> {
                // Simulate email sending
                try {
                    Thread.sleep(300);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new RuntimeException(e);
                }
                return "Email sent to " + email;
            });
            System.out.println("✓ " + emailStatus);
            System.out.println();
            
            System.out.println("=== Onboarding Complete ===");
            return new OnboardingResult(employeeId, laptopId, accessStatus, emailStatus);
            
        } catch (StepExecutionException e) {
            System.err.println("Workflow failed: " + e.getMessage());
            throw e;
        }
    }
    
    /**
     * Result object for the onboarding workflow.
     */
    public static class OnboardingResult {
        private final String employeeId;
        private final String laptopId;
        private final String accessStatus;
        private final String emailStatus;
        
        public OnboardingResult(String employeeId, String laptopId, 
                              String accessStatus, String emailStatus) {
            this.employeeId = employeeId;
            this.laptopId = laptopId;
            this.accessStatus = accessStatus;
            this.emailStatus = emailStatus;
        }
        
        public String getEmployeeId() {
            return employeeId;
        }
        
        public String getLaptopId() {
            return laptopId;
        }
        
        public String getAccessStatus() {
            return accessStatus;
        }
        
        public String getEmailStatus() {
            return emailStatus;
        }
        
        @Override
        public String toString() {
            return String.format(
                "OnboardingResult{employeeId='%s', laptopId='%s', accessStatus='%s', emailStatus='%s'}",
                employeeId, laptopId, accessStatus, emailStatus);
        }
    }
}


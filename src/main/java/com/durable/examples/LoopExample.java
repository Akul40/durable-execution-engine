package com.durable.examples;

import com.durable.engine.Context;
import com.durable.engine.Engine;

/**
 * Example demonstrating how the engine handles loops and conditionals.
 * 
 * This shows that steps with the same ID can be called multiple times
 * (e.g., in a loop) and each invocation gets a unique sequence number.
 */
public class LoopExample {
    
    public static void main(String[] args) {
        Engine engine = new Engine();
        Context ctx = new Context();
        
        System.out.println("=== Loop Example ===");
        System.out.println("Workflow ID: " + ctx.getWorkflowId());
        System.out.println();
        
        // Example 1: Loop with same step ID
        System.out.println("Processing items in a loop:");
        String[] items = {"item1", "item2", "item3"};
        
        for (int i = 0; i < items.length; i++) {
            final String item = items[i];
            String result = engine.step(ctx, "process_item", () -> {
                System.out.println("  Processing: " + item);
                // Simulate work
                try {
                    Thread.sleep(100);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                return "Processed: " + item;
            });
            System.out.println("  Result: " + result);
        }
        
        System.out.println();
        System.out.println("=== Conditional Example ===");
        
        // Example 2: Conditional step execution
        boolean shouldExecute = true;
        
        if (shouldExecute) {
            String result = engine.step(ctx, "conditional_step", () -> {
                System.out.println("  Conditional step executed");
                return "Conditional result";
            });
            System.out.println("  Result: " + result);
        }
        
        System.out.println();
        System.out.println("=== Resume Test ===");
        System.out.println("If you restart this program with the same workflow ID,");
        System.out.println("all completed steps will be skipped (memoized).");
    }
}


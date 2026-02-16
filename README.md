# Durable Execution Engine

A native Java implementation of a Durable Execution Engine that allows workflows to be interrupted at any point and resumed from the exact point of failure without re-executing previously completed side effects.

## Overview

Unlike standard programs where a crash wipes memory and requires a full restart, a Durable Workflow can be interrupted at any point (e.g., process killed, power loss) and, upon restart, resume from the exact point of failure without re-executing previously completed side effects.

This architecture is inspired by "durable execution" patterns used by systems like DBOS, Temporal, Cadence, and Azure Durable Functions.

## Architecture

### Core Components

1. **Engine** (`com.durable.engine.Engine`): The core execution engine that provides the `step` primitive and workflow orchestration.

2. **Context** (`com.durable.engine.Context`): Tracks workflow ID and maintains a logical clock (sequence counter) for step identification.

3. **PersistenceLayer** (`com.durable.engine.PersistenceLayer`): Thread-safe persistence layer using SQLite to store step results.

4. **Step Primitive**: The `step` method that wraps functions with side effects, providing memoization and durability.

### Key Features

- **Memoization**: Steps are checked against persistent storage before execution. If a step has been completed before, the cached result is returned.
- **Sequence Management**: Uses a logical clock (sequence counter) to uniquely identify steps, even when they share the same ID (e.g., in loops).
- **Concurrency**: Supports parallel step execution using `CompletableFuture`.
- **Thread Safety**: Handles concurrent database writes with retry logic for SQLITE_BUSY errors.
- **Automatic Step ID Generation**: (Bonus) Can automatically generate step IDs from stack traces, eliminating the need for manual IDs.

## Sequence Tracking and Loops

The engine uses a **logical clock** (atomic sequence counter) to track step execution order. Each step invocation increments the sequence counter, creating a unique identifier even when steps share the same ID.

### How It Works

1. **Step Key Generation**: Each step is identified by a combination of:
   - `workflow_id`: Unique identifier for the workflow instance
   - `step_id`: User-provided or auto-generated step identifier
   - `sequence`: Atomic counter that increments with each step invocation

2. **Loop Support**: When a step is called multiple times (e.g., in a loop), each invocation gets a unique sequence number:
   ```java
   for (int i = 0; i < 3; i++) {
       engine.step(ctx, "process_item", () -> {
           // This step will have sequence 1, 2, 3 respectively
           return processItem(items[i]);
       });
   }
   ```

3. **Database Schema**: The `steps` table stores:
   - `workflow_id`: Links steps to a workflow instance
   - `step_key`: Combination of step_id and sequence (for indexing)
   - `sequence`: Logical clock value
   - `status`: COMPLETED, FAILED, or IN_PROGRESS
   - `serialized_output`: JSON-serialized result
   - `error`: Error message if failed

## Thread Safety and Concurrency

### Parallel Execution

The engine supports parallel step execution using `CompletableFuture`:

```java
String[] results = engine.parallel(ctx,
    new Engine.StepDefinition<>("step1", () -> doWork1()),
    new Engine.StepDefinition<>("step2", () -> doWork2())
);
```

### Database Concurrency

The persistence layer ensures thread safety through:

1. **ReentrantLock**: A single lock guards all database operations, preventing concurrent writes.

2. **Retry Logic**: When SQLite returns `SQLITE_BUSY` (error code 5), the engine retries with exponential backoff:
   - Maximum 10 retries
   - Exponential backoff: 50ms, 100ms, 150ms, etc.

3. **IN_PROGRESS Status**: Steps are marked as `IN_PROGRESS` before execution to handle the "Zombie Step" problem (crash between execution and commit).

### Zombie Step Problem

The "Zombie Step" problem occurs when a process crashes between executing a step and committing the result to the database. Our solution:

1. Mark step as `IN_PROGRESS` before execution
2. Execute the step function
3. Update status to `COMPLETED` with result, or `FAILED` with error
4. On resume, steps with `IN_PROGRESS` status are re-executed (they didn't complete)

## Usage

### Basic Step Execution

```java
Engine engine = new Engine();
Context ctx = new Context();

// Manual step ID
String result = engine.step(ctx, "my_step", () -> {
    // Side effect operation (API call, DB write, etc.)
    return performOperation();
});

// Automatic step ID (bonus feature)
String result = engine.step(ctx, () -> {
    // Step ID is auto-generated from stack trace
    return performOperation();
});
```

### Parallel Steps

```java
String[] results = engine.parallel(ctx,
    new Engine.StepDefinition<>("step1", () -> operation1()),
    new Engine.StepDefinition<>("step2", () -> operation2()),
    new Engine.StepDefinition<>("step3", () -> operation3())
);
```

### Complete Workflow Example

See `examples/onboarding/EmployeeOnboardingWorkflow.java` for a complete example demonstrating:
- Sequential steps
- Parallel steps
- Workflow resumption

## Building and Running

### Prerequisites

- Java 11 or higher
- Maven 3.6+

### Build

```bash
mvn clean package
```

### Run CLI Demo

```bash
java -cp target/durable-execution-engine-1.0.0-jar-with-dependencies.jar com.durable.main.App
```

### CLI Options

1. **Run complete workflow**: Executes the full onboarding workflow
2. **Simulate crash after Step 1**: Demonstrates durability by interrupting after the first step
3. **Simulate crash after Step 2 & 3**: Demonstrates durability with parallel steps
4. **Resume workflow**: Resumes a previously interrupted workflow (skips completed steps)
5. **Exit**: Quit the application

## Testing Durability

1. Run the CLI and select option 2 or 3 to simulate a crash
2. The application will exit, but step results are persisted to SQLite
3. Run the CLI again and select option 4 to resume
4. Observe that completed steps are skipped (no re-execution)

## Database

The engine uses SQLite (`workflow_state.db`) to persist step results. The database is created automatically on first run.

### Schema

```sql
CREATE TABLE steps (
    workflow_id TEXT NOT NULL,
    step_key TEXT NOT NULL,
    sequence INTEGER NOT NULL,
    status TEXT NOT NULL,
    serialized_output TEXT,
    error TEXT,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (workflow_id, step_key, sequence)
);
```

## Project Structure

```
src/main/java/com/durable/
├── engine/              # Core engine implementation
│   ├── Context.java     # Workflow context and sequence tracking
│   ├── Engine.java      # Main engine with step primitive
│   ├── PersistenceLayer.java  # Thread-safe database layer
│   ├── StepResult.java  # Step result data structure
│   └── StepExecutionException.java
├── examples/
│   └── onboarding/
│       └── EmployeeOnboardingWorkflow.java  # Example workflow
└── main/
    └── App.java         # CLI application
```

## API Design

The API is designed to be idiomatic Java:

- **Type Safety**: Uses generics to support any return type
- **No DSLs**: Workflows are written in standard Java code
- **Functional Style**: Uses `Supplier<T>` for step functions
- **Exception Handling**: Proper exception propagation and persistence

## Limitations and Future Improvements

- **Type Deserialization**: Currently uses `Object.class` for deserialization. Could be improved with type tokens.
- **Database**: Uses SQLite (file-based). Could be extended to support other RDBMS.
- **Workflow Recovery**: Currently manual resume. Could add automatic recovery on startup.
- **Step Timeouts**: No timeout mechanism for long-running steps.

## License

This project is created for educational purposes as part of an assignment.


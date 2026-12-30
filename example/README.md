# Workflow Spring Boot Starter - Examples

This directory contains comprehensive examples demonstrating different aspects of the Workflow Spring Boot Starter.

## Available Examples

### 1. **Simple Payment Processing** (`exemple_simple_process_payement`)
**Difficulty:** ⭐ Beginner
**Best For:** Getting started, understanding basics

A straightforward example demonstrating basic workflow concepts with order validation and payment processing.

**Key Features:**
- `@Task` beans implementing `ContextualTask`
- `WorkflowEngine.startWorkflow` with a list of bean names
- Failed step and `caseInfo`
- In-memory storage

[View Simple Example →](./exemple_simple_process_payement)

---

### 2. **Complex E-Commerce Workflow** (`complex-ecommerce-workflow`) ⭐ NEW
**Difficulty:** ⭐⭐⭐ Advanced
**Best For:** Learning complex workflows, conditional logic

An e-commerce order processing system with 10 tasks, a conditional route, pend/resume and failure paths.

**Key Features:**
- ✅ **10+ Sequential Tasks** - Complete order processing pipeline
- ✅ **Conditional Routing** - Customer type-based workflow paths (VIP/Corporate/Regular)
- ✅ **Complex Business Logic** - Discounts, shipping, inventory management
- ✅ **Variable Passing** - Data flow between tasks
- ✅ **Error Handling** - Validation and failure scenarios
- ✅ **Pend and Resume** - Out-of-stock orders wait in a work basket until restocked

**Workflow Steps:**
```
ValidateOrder → CustomerTypeRoute ─discounted→ ApplyDiscount ─┐
                                  └standard──────────────────┴→ CheckInventory
→ ReserveInventory → CalculateShipping → ProcessPayment
→ UpdateInventory → NotifyWarehouse → ArrangeShipping
→ SendConfirmation
```

**Quick Start:**
```bash
cd complex-ecommerce-workflow
mvn spring-boot:run

# Test VIP order processing
curl -X POST http://localhost:8080/api/orders/sample/vip
```

[View Complex Workflow Example →](./complex-ecommerce-workflow)

---

### 3. **Concurrent Workflow Execution** (`concurrent-workflow-execution`) ⭐ NEW
**Difficulty:** ⭐⭐⭐⭐ Expert
**Best For:** High-throughput systems, concurrent processing

Demonstrates concurrent workflow execution spread over four engines by pluggable selection strategies, with async processing and real-time statistics.

**Key Features:**
- ✅ **Async Execution** - Background workflow processing with @Async
- ✅ **Concurrent Processing** - Multiple workflows running simultaneously
- ✅ **Multiple Engines** - Engine selection strategies (round robin, priority, hash, ...)
- ✅ **Batch Processing** - Process 10-1000+ requests efficiently
- ✅ **Stress Testing** - Test system limits and throughput
- ✅ **Real-Time Stats** - Monitor workflow execution metrics

**Quick Start:**
```bash
cd concurrent-workflow-execution
mvn spring-boot:run

# Process 50 requests concurrently
curl -X POST http://localhost:8081/api/processing/batch/medium

# Stress test with 200 requests
curl -X POST "http://localhost:8081/api/processing/stress-test?count=200"

# Get statistics
curl http://localhost:8081/api/processing/stats
```

[View Concurrent Execution Example →](./concurrent-workflow-execution)

---

## Comparison Matrix

| Feature | Simple | Complex | Concurrent |
|---------|--------|---------|------------|
| **Tasks** | 2 | 10 + 1 route | 4 |
| **Conditional Routing** | ❌ | ✅ | ❌ |
| **Async Execution** | ❌ | ❌ | ✅ |
| **Concurrent Processing** | ❌ | ❌ | ✅ |
| **Business Logic Complexity** | Low | High | Medium |
| **Pend / Resume** | ❌ | ✅ | ❌ |
| **Performance Monitoring** | ❌ | ❌ | ✅ |
| **Best For** | Learning | Production | High-throughput |
| **Port** | 8080 | 8080 | 8081 |

## Learning Path

### Beginner → Intermediate → Advanced

1. **Start Here**: `exemple_simple_process_payement`
   - Understand basic concepts
   - Learn task creation with @Task
   - Start cases with `WorkflowEngine`

2. **Level Up**: `complex-ecommerce-workflow`
   - Master conditional routing
   - Build complex business logic
   - Handle multiple tasks and variables

3. **Expert**: `concurrent-workflow-execution`
   - Implement async processing
   - Manage concurrent workflows
   - Optimize performance and throughput

## Common Patterns Demonstrated

### Pattern 1: Sequential Task Execution
**Used in:** Simple, Concurrent

```java
@Autowired WorkflowEngine workflowEngine;

WorkflowContext ctx = workflowEngine.startWorkflow(
        orderId,
        List.of("validateOrderTask", "processPaymentTask"),   // @Task bean names
        Map.of("amountCents", 9999L));
CaseStatus status = workflowEngine.statusOf(ctx);              // COMPLETED / PENDING / FAILED
```

### Pattern 2: Conditional Routing
**Used in:** Complex E-Commerce Workflow

```java
@Route("customerTypeRoute")
public class CustomerTypeRoute implements ContextualRoute {
    @Override
    public RouteResponse execute(WorkflowContext ctx) {
        String type = (String) Variables.get(ctx, "customerType");
        return StepResponses.branch("VIP".equals(type) ? "discounted" : "standard");
    }
}
```

The definition (tasks, route, branches) is built with `WorkflowEngine.buildDefinitionFromNodes(...)`.

### Pattern 3: Concurrent Execution over Several Engines
**Used in:** Concurrent Workflow Execution

```java
CompletableFuture.supplyAsync(
        () -> workflowEngine.startWorkflow(requestId, engineName, STEPS, variables),
        taskExecutor);
```

Every `WorkflowEngine` operation uses its own `RuntimeService`: cases with different ids run
concurrently with no locking.

### Pattern 4: Stateless Tasks and Process Variables
**Used in:** All examples

Tasks are singleton beans shared by every case: they read inputs from and write outputs to the
process variables, never to fields.

```java
@Task("processPaymentTask")
public class ProcessPaymentTask implements ContextualTask {
    @Override
    public TaskResponse execute(WorkflowContext ctx) {
        Long amountCents = (Long) Variables.get(ctx, "amountCents");
        if (amountCents == null || amountCents <= 0) {
            return StepResponses.error("Invalid amount");          // case FAILED
        }
        Variables.set(ctx, "status", "PAYMENT_PROCESSED");
        return StepResponses.proceed();
    }
}
```

### Pattern 5: Pend and Resume
**Used in:** Complex E-Commerce Workflow

```java
return StepResponses.pendAndRetry("backorder");                 // in a task
workflowEngine.resumeWorkflow(orderId, Map.of("restocked", true)); // later
workflowEngine.caseInfo(orderId);                                // status, work basket, error, variables
```

## Running All Examples

### Prerequisites

```bash
# JDK 25; install the workflow starter
cd ../
mvn clean install
```

### Run Examples Concurrently

```bash
# Terminal 1 - Complex Workflow (port 8080)
cd example/complex-ecommerce-workflow
mvn spring-boot:run

# Terminal 2 - Concurrent Execution (port 8081)
cd example/concurrent-workflow-execution
mvn spring-boot:run

# Terminal 3 - Test endpoints
curl -X POST http://localhost:8080/api/orders/sample/vip
curl -X POST http://localhost:8081/api/processing/batch/small
```

## Example-Specific Configuration

### Simple Payment Processing
```yaml
server.port: 8080
workflow.engines[0].name: order-engine
workflow.engines[0].storage.type: memory
```

### Complex E-Commerce Workflow
```yaml
server.port: 8080
workflow.engines[0].name: ecommerce-engine
workflow.engines[0].storage.type: memory
```

### Concurrent Workflow Execution
```yaml
server.port: 8081
processing.engine-selection.strategy: ROUND_ROBIN   # example property
workflow.engines[0..3].name: processing-engine-0 .. processing-engine-3
workflow.engines[0..3].storage.type: memory
```

Thread pool: `taskExecutor` bean in `ConcurrentWorkflowApplication` (10 core / 50 max threads, queue 100).

## Testing the Examples

### Automated Testing Script

```bash
#!/bin/bash

echo "Testing Complex E-Commerce Workflow..."
curl -X POST http://localhost:8080/api/orders/sample/vip
curl -X POST http://localhost:8080/api/orders/sample/corporate
curl -X POST http://localhost:8080/api/orders/sample/international

echo "\nTesting Concurrent Workflow Execution..."
curl -X POST http://localhost:8081/api/processing/batch/small
curl -X POST http://localhost:8081/api/processing/batch/medium
curl http://localhost:8081/api/processing/stats

echo "\nAll tests completed!"
```

## Key Takeaways

### From Simple Example
- ✅ Basic workflow structure
- ✅ Task creation with `@Task`
- ✅ `WorkflowEngine.startWorkflow` / `statusOf` / `caseInfo`
- ✅ REST API integration

### From Complex Example
- ✅ 10 tasks in a single workflow
- ✅ Conditional routing with a `@Route` `ContextualRoute`
- ✅ Pend (`pendAndRetry`) and `resumeWorkflow`
- ✅ Complex business logic (discounts, inventory, shipping)
- ✅ Variable passing between tasks
- ✅ Error handling and validation

### From Concurrent Example
- ✅ Async workflow execution with `@Async`
- ✅ Several engines and engine selection strategies
- ✅ Concurrent batch processing
- ✅ Performance monitoring
- ✅ Stress testing capabilities
- ✅ Thread pool configuration

## Next Steps

1. **Explore the code** - Each example is fully documented
2. **Run the examples** - Follow the quick start guides
3. **Modify the workflows** - Experiment with different configurations
4. **Build your own** - Use these as templates for your workflows

## Support & Documentation

- **Main README**: [../README.md](../README.md)
- **API Documentation**: See individual example READMEs
- **Issue Tracker**: Report issues on GitHub

## Contributing

Have a great example idea? Contributions are welcome!

1. Create a new directory under `example/`
2. Follow the naming convention: `descriptive-workflow-name`
3. Include a comprehensive README
4. Add to this master README

---

**Happy Workflow Building!** 🚀

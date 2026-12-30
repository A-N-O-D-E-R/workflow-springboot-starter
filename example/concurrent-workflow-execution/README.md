# Concurrent Workflow Execution Example

Runs many workflow cases **concurrently**, spread over **four engines** by a pluggable
**engine selection strategy**, with async processing and live statistics.

## Features Demonstrated

- ✅ **Concurrent cases** — many cases started at once from a thread pool, no locking or retry needed
- ✅ **Multiple engines** — four `memory` engines; each request goes to one of them
- ✅ **Engine selection strategies** — round robin, priority, hash, type, random, user affinity
- ✅ **Async execution** — `@Async` single requests, `CompletableFuture` batches
- ✅ **Stateless tasks** — singleton `@Task` beans shared by all concurrent cases
- ✅ **Statistics** — completed / failed counts and cases per engine

## Architecture

```
Controller -> ConcurrentWorkflowService -> taskExecutor pool (10-50 threads)
                    |                              |
          EngineSelectionStrategy        WorkflowEngine.startWorkflow(id, engine, steps, vars)
                                                   |
                      validateRequest -> processData -> generateResult -> notifyUser
```

Why no locking: `WorkflowEngine` uses a **new `RuntimeService` for every operation**, so cases with
different ids run concurrently. Only operations on the *same* case must be serialized by the caller
(here every request has its own case id). The tasks keep no state: each case's data lives in its
process variables.

## Running

Requirements: JDK 25, Maven, and the starter installed locally (`mvn install` at the repository root).

```bash
cd example/concurrent-workflow-execution
mvn spring-boot:run
```

The application listens on `http://localhost:8081`.

## API

### Single request (async)

```bash
curl -X POST http://localhost:8081/api/processing/single \
  -H "Content-Type: application/json" \
  -d '{"requestId": "R1", "userId": "u1", "type": "IMAGE_PROCESSING", "dataItems": ["a", "b"], "priority": 8}'

# with a specific strategy
curl -X POST http://localhost:8081/api/processing/single/PRIORITY_BASED \
  -H "Content-Type: application/json" \
  -d '{"requestId": "R2", "userId": "u1", "type": "VIDEO_PROCESSING", "dataItems": ["a"], "priority": 2}'
```

Both answer `{"status": "accepted", ...}` immediately; the case runs on the pool.

### State of a request's case

```bash
curl http://localhost:8081/api/processing/requests/R1
```

```json
{"requestId": "R1", "status": "COMPLETED", "workBasket": null, "error": null, "processedCount": 2, "resultId": "RESULT-R1"}
```

A request with no data items fails at `validateRequestTask`:
`{"status": "FAILED", "workBasket": "workflow_error", "error": "No data items", ...}`.

### Batches

```bash
curl -X POST http://localhost:8081/api/processing/batch/small    # 10 requests concurrently
curl -X POST http://localhost:8081/api/processing/batch/medium   # 50 requests concurrently
curl -X POST http://localhost:8081/api/processing/batch/large    # 100 requests, batches of 20
curl -X POST "http://localhost:8081/api/processing/stress-test?count=200"
```

### Statistics and strategies

```bash
curl http://localhost:8081/api/processing/stats
curl -X POST http://localhost:8081/api/processing/stats/reset
curl http://localhost:8081/api/processing/strategies
```

```json
{"totalStarted": 50, "totalCompleted": 50, "totalFailed": 0, "currentlyRunning": 0,
 "casesPerEngine": {"processing-engine-0": 13, "processing-engine-1": 13, "processing-engine-2": 12, "processing-engine-3": 12}}
```

## Implementation

### Starting a case on the selected engine

```java
public static final List<String> STEPS =
        List.of("validateRequestTask", "processDataTask", "generateResultTask", "notifyUserTask");

public CaseStatus process(DataProcessingRequest request, String strategyName) {
    String engineName = getStrategy(strategyName).selectEngine(request, availableEngines);
    WorkflowContext ctx = workflowEngine.startWorkflow(
            request.getRequestId(), engineName, STEPS,
            Map.of("userId", request.getUserId(),
                   "type", request.getType().name(),
                   "dataItems", List.copyOf(request.getDataItems()),
                   "priority", request.getPriority()));
    return workflowEngine.statusOf(ctx);   // COMPLETED / PENDING / FAILED
}
```

`availableEngines` are the configured engine names (`WorkflowRuntimes.names()`).

### Concurrent batch

```java
List<CompletableFuture<CaseStatus>> futures = requests.stream()
        .map(r -> CompletableFuture.supplyAsync(() -> process(r, defaultStrategyName), executor))
        .toList();
CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new)).join();
```

`executor` is the `taskExecutor` bean (`ConcurrentWorkflowApplication`: 10 core / 50 max threads,
queue of 100). Single requests use `@Async("taskExecutor")`.

### Stateless task

```java
@Task("processDataTask")
public class ProcessDataTask implements ContextualTask {

    @Override
    public TaskResponse execute(WorkflowContext ctx) {
        List<String> items = dataItems(ctx);
        for (String ignored : items) {
            sleep(millisPerItem(string(ctx, TYPE)));   // simulated work
        }
        Variables.set(ctx, PROCESSED_COUNT, items.size());
        return StepResponses.proceed();
    }
}
```

### Processing time per item

| Type | Time per item |
|------|---------------|
| IMAGE_PROCESSING | 200ms |
| VIDEO_PROCESSING | 500ms |
| DOCUMENT_PROCESSING | 150ms |
| DATA_ANALYSIS | 300ms |
| REPORT_GENERATION | 400ms |

## Configuration

```yaml
processing:
  engine-selection:
    # ROUND_ROBIN | PRIORITY_BASED | HASH_BASED | TYPE_BASED | RANDOM | USER_AFFINITY
    strategy: ROUND_ROBIN

workflow:
  engines:
    - name: processing-engine-0
      storage:
        type: memory
    - name: processing-engine-1
      storage:
        type: memory
    - name: processing-engine-2
      storage:
        type: memory
    - name: processing-engine-3
      storage:
        type: memory
```

`processing.engine-selection.strategy` belongs to this example; the `workflow.*` keys are the
starter's. See [ENGINE_SELECTION_STRATEGIES.md](ENGINE_SELECTION_STRATEGIES.md) for each strategy.

## Tuning

- Thread pool: `taskExecutor()` in `ConcurrentWorkflowApplication`.
- `workflow.runtime.threads` only sizes the pool for parallel route branches (none here).
- With `jdbc` storage, every engine can share the same tables; cases then survive restarts and can be
  resumed from any instance.

## Related examples

- `exemple_simple_process_payement` — basic workflow
- `complex-ecommerce-workflow` — routes, pend/resume, failures

# workflow-spring-boot-starter

Spring Boot 4 integration of the [`workflow`](https://github.com/A-N-O-D-E-R/workflow) engine:
engines declared in configuration, tasks as Spring beans, durable PostgreSQL storage, and a
`WorkflowEngine` facade to start, resume and reopen cases.

- Java 25, Spring Boot 4.1, `io.github.a-n-o-d-e-r:workflow` 0.2.
- License: Apache 2.0.

## Installation

```xml
<dependency>
    <groupId>io.github.a-n-o-d-e-r</groupId>
    <artifactId>workflow-spring-boot-starter</artifactId>
    <version>0.2.0</version>
</dependency>
<!-- for the JDBC storage -->
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-jdbc</artifactId>
</dependency>
```

## Quick start

Tasks are beans annotated with `@Task` (a `@Component`). Implement `ContextualTask` when the task
needs to know which case it runs for — the singleton bean is then safely shared by concurrent cases:

```java
@Task("approval")
class Approval implements ContextualTask {
    @Override
    public TaskResponse execute(WorkflowContext context) {
        return isApproved(context.getCaseId())
                ? StepResponses.proceed()
                : StepResponses.pend("approvers"); // waits in a work basket; resuming runs the next step
    }
}

@Route("amountRoute")
class AmountRoute implements ContextualRoute {
    @Override
    public RouteResponse execute(WorkflowContext context) {
        return StepResponses.branch((Integer) Variables.get(context, "amount") > 1000 ? "manual" : "auto");
    }
}
```

`InvokableTask`/`InvokableRoute` (no context) are accepted too; `@Task`/`@Route` beans that
implement neither interface fail at startup.

- `StepResponses`: `proceed()`, `pend(basket)`, `pendAndRetry(basket)`, `error(message)` (pends in
  the configured error work basket), `branch(...)`, `routeError(message)`.
- `Variables`: `set(context, name, value)` / `get(context, name)` / `of(map)` with the variable type
  inferred from the value.

```yaml
workflow:
  engines:
    - name: main
      storage:
        type: jdbc
        jdbc:
          initialize-schema: true   # or manage the DDL with Liquibase/Flyway
```

```java
@Autowired WorkflowEngine engine;

engine.startWorkflow("order-42", "main", List.of("prepare", "approval"), Map.of("customer", "c-1"));
// ... later, from any instance, after the approval happened:
engine.resumeWorkflow("order-42", "main", null);
```

Each step of a definition built from bean names is named after its bean. A definition stored as a
journey JSON document (wrapped in `{"journey": ...}` or bare) is parsed with
`WorkflowEngine.parseDefinition(json)`.

After `startWorkflow`/`resumeWorkflow`, `engine.statusOf(context)` tells whether the case is
`COMPLETED`, `PENDING` (in a work basket) or `FAILED` (in the error work basket).

`engine.caseInfo(caseId)` reads the persisted state of any case (status, work basket, pending step,
error of the failed step, variables). `engine.cancelWorkflow(caseId)` cancels a case that has not
completed: it can no longer be resumed and `caseInfo` reports it `CANCELLED` (process variable
`workflow_cancelled`). Like a resume, serialize it with other operations on the same case.

### Step interceptors

A `StepInterceptor` bean runs around every task and route (step history, metrics, tracing); several
run in `@Order` order:

```java
@Component
class Timing implements StepInterceptor {
    public TaskResponse aroundTask(WorkflowContext context, String component, Supplier<TaskResponse> next) {
        long start = System.nanoTime();
        try { return next.get(); } finally { record(component, System.nanoTime() - start); }
    }
}
```

## Configuration

| Property | Default | Meaning |
|---|---|---|
| `workflow.runtime.threads` | `10` | Threads running parallel route branches (0 = calling thread) |
| `workflow.runtime.idle-timeout` | `30s` | Idle time before a branch thread is released |
| `workflow.runtime.key-separator` | `_` | Separator in persistence keys |
| `workflow.runtime.error-workbasket` | `workflow_error` | Work basket of a case whose step threw |
| `workflow.engines[n].name` | — | Engine name; the first engine is the default |
| `workflow.engines[n].storage.type` | `memory` | `jdbc`, `memory`, `file` or `custom` |
| `workflow.engines[n].storage.jdbc.document-table` | `workflow_document` | JSON documents table |
| `workflow.engines[n].storage.jdbc.counter-table` | `workflow_counter` | Counters table |
| `workflow.engines[n].storage.jdbc.initialize-schema` | `false` | Create both tables at startup |
| `workflow.engines[n].storage.file-path` | `./workflow-data` | Directory of the `file` storage |
| `workflow.engines[n].storage.custom-bean-name` | — | `WorkflowStore` bean of the `custom` storage |
| `workflow.engines[n].sla.enabled` | `false` | Pass SLA milestones to an `SlaQueueManager` |

### Storage

- **jdbc** — durable, for production. Every persisted object (definition, case state, SLA, audit
  log) is a JSON document (`WorkflowJson` of the engine) in PostgreSQL; any instance can resume any
  case after a restart. DDL: `classpath:com/anode/workflow/spring/storage/schema-postgresql.sql`.
- **file** — one JSON file per key; development only.
- **memory** — lost on restart; tests and demos.
- **custom** — your own `com.anode.workflow.storage.WorkflowStore` bean (`get`, `saveOrUpdate`, `incrCounter`).

### Custom components

`@WorkflowComponentFactory`, `@WorkflowEventHandler` and `@SlaQueueManagerComponent` are
`@Component`s: annotate your `WorkflowComponantFactory`, `EventHandler` or `SlaQueueManager` and it
replaces the default (bean lookup by step component name, no-op handler, no-op SLA manager).
Step interceptors only apply to the default factory.

## Concurrency

A `RuntimeService` carries the state of the case it operates on, so `WorkflowEngine` uses a new one
for every operation (see `WorkflowRuntimes`). Operations on **different** cases can run
concurrently; concurrent operations on the **same** case must be serialized by the caller, for
example with a row lock in the caller's transaction.

## Build

```bash
mvn verify      # JDK 25; the JDBC tests start PostgreSQL with Testcontainers (Docker required)
```

Releases: `mvn release:prepare` creates a `v<version>` tag; GitHub Actions publishes to Maven Central.

# Simple Payment Processing Example

The smallest useful application of the Workflow Spring Boot Starter: an order runs through a
two-step workflow `validateOrderTask -> processPaymentTask` on an in-memory engine.

It shows:
- tasks as `@Task` beans implementing `ContextualTask`
- starting a case with `WorkflowEngine.startWorkflow(caseId, engine, beanNames, variables)`
- passing data through process variables (`Variables.get` / `Variables.set`)
- failing a step with `StepResponses.error(...)` and reading the case back with `caseInfo`

## Running

Requirements: JDK 25, Maven, and the starter installed locally (`mvn install` at the repository root).

```bash
cd example/exemple_simple_process_payement
mvn spring-boot:run
```

The application listens on `http://localhost:8080`.

## API

### Create a valid order

```bash
curl -X POST http://localhost:8080/api/orders \
  -H "Content-Type: application/json" \
  -d '{"customerName": "John Doe", "amount": 99.99}'
```

```json
{"orderId": "8f7a3c21-...", "customerName": "John Doe", "amount": 99.99, "status": "PAYMENT_PROCESSED"}
```

### Create an invalid order (zero amount)

```bash
curl -X POST http://localhost:8080/api/orders \
  -H "Content-Type: application/json" \
  -d '{"orderId": "o2", "customerName": "Jane Smith", "amount": 0}'
```

```json
{"orderId": "o2", "customerName": "Jane Smith", "amount": 0.0, "status": "INVALID"}
```

### Read the state of an order's case

```bash
curl http://localhost:8080/api/orders/o2
```

```json
{"orderId": "o2", "caseStatus": "FAILED", "orderStatus": "INVALID", "workBasket": "workflow_error",
 "pendingStep": "start", "error": "Order amount must be positive"}
```

`caseStatus` is `COMPLETED`, `PENDING`, `FAILED`, `CANCELLED` or `RUNNING`. A failed step pends the
case in the error work basket (`workflow.runtime.error-workbasket`, default `workflow_error`).

### Other endpoints

```bash
curl http://localhost:8080/api/orders/health   # liveness
curl http://localhost:8080/api/debug/tasks     # @Task beans discovered by the starter
```

`test-requests.sh` sends a few sample requests.

## Code walkthrough

### Tasks

Tasks are singleton beans shared by every case, so they keep no per-order state: they read their
inputs from the process variables and write their results back.

```java
@Task("validateOrderTask")
public class ValidateOrderTask implements ContextualTask {

    @Override
    public TaskResponse execute(WorkflowContext context) {
        Long amountCents = (Long) Variables.get(context, "amountCents");
        if (amountCents != null && amountCents > 0) {
            Variables.set(context, "status", "VALIDATED");
            return StepResponses.proceed();
        }
        Variables.set(context, "status", "INVALID");
        return StepResponses.error("Order amount must be positive");
    }
}
```

The default component factory resolves each step's component by bean name: no factory class to
write.

### Starting the workflow

```java
@Service
@RequiredArgsConstructor
public class OrderWorkflowService {

    private final WorkflowEngine workflowEngine;

    public Order processOrder(Order order) {
        long amountCents = Math.round(order.getAmount() * 100);
        WorkflowContext ctx = workflowEngine.startWorkflow(
                order.getOrderId(),
                "order-engine",
                List.of("validateOrderTask", "processPaymentTask"),
                Map.of("customerName", order.getCustomerName(), "amountCents", amountCents));

        CaseStatus caseStatus = workflowEngine.statusOf(ctx);   // COMPLETED / PENDING / FAILED
        order.setStatus((String) Variables.get(ctx, "status"));
        return order;
    }
}
```

Process variables are simple values (`String`, `Long`, ...) so their type is inferred and they
persist as readable values with any storage.

### Reading a case back

```java
workflowEngine.caseInfo(orderId, "order-engine")
        .map(info -> info.status() + " " + info.variables().getString("status"));
```

## Configuration

```yaml
workflow:
  runtime:
    threads: 0                 # no parallel routes: run steps on the calling thread
  engines:
    - name: order-engine       # the first engine is the default one
      storage:
        type: memory           # memory | file | jdbc | custom
```

`memory` storage is lost on restart. For durable storage use `jdbc` (PostgreSQL) — see the
[main README](../../README.md).

## Adding a task

```java
@Task("sendConfirmationTask")
public class SendConfirmationTask implements ContextualTask {
    @Override
    public TaskResponse execute(WorkflowContext context) {
        log.info("Confirming order {}", context.getCaseId());
        return StepResponses.proceed();
    }
}
```

and add `"sendConfirmationTask"` to the list of bean names passed to `startWorkflow`.

## Common issues

- `IllegalArgumentException: No @Task registered with bean name: myTask` — the name given to
  `startWorkflow` must be the bean name set in `@Task("myTask")`.
- `Bean 'x' is annotated with @Task but implements neither InvokableTask nor ContextualTask` — the
  starter checks this at startup.

# Complex E-Commerce Workflow Example

An e-commerce order workflow with **10 tasks**, a **conditional route**, a **pend/resume** step
and a **failure** path.

## Features Demonstrated

- ✅ **10 tasks + 1 route** — complete order processing pipeline
- ✅ **Conditional routing** — a `@Route` bean picks the branch from the customer type
- ✅ **Pend and resume** — an out-of-stock order waits in the `backorder` work basket until restocked
- ✅ **Error handling** — a failed step pends the case in the error work basket with its message
- ✅ **Variable passing** — tasks exchange data only through process variables
- ✅ **Definition from nodes** — tasks, route and branches built with `buildDefinitionFromNodes`

## Workflow

```
validateOrder -> customerType (route) --discounted--> applyDiscount --+
                                      \--standard---------------------+--> checkInventory
  -> reserveInventory -> calculateShipping -> processPayment -> updateInventory
  -> notifyWarehouse -> arrangeShipping -> sendConfirmation
```

| Step | Bean | Description |
|------|------|-------------|
| validateOrder | `validateOrderTask` | Total ≥ 0 and at least one item, else fails the case |
| customerType | `customerTypeRoute` (`@Route`) | VIP / CORPORATE / promo code → `discounted`, others → `standard` |
| applyDiscount | `applyDiscountTask` | VIP 20%, corporate 15%, promo code 10% |
| checkInventory | `checkInventoryTask` | Out of stock → `pendAndRetry("backorder")` |
| reserveInventory | `reserveInventoryTask` | Reserves the items |
| calculateShipping | `calculateShippingTask` | 10.00 domestic, 50.00 international, +5.00 gift wrap |
| processPayment | `processPaymentTask` | Charges final amount + shipping; `CRYPTOCURRENCY` is declined (error) |
| updateInventory | `updateInventoryTask` | Deducts stock |
| notifyWarehouse | `notifyWarehouseTask` | Alerts the warehouses |
| arrangeShipping | `arrangeShippingTask` | Sets the tracking number |
| sendConfirmation | `sendConfirmationEmailTask` | Confirms to the customer |

## Running

Requirements: JDK 25, Maven, and the starter installed locally (`mvn install` at the repository root).

```bash
cd example/complex-ecommerce-workflow
mvn spring-boot:run
```

The application listens on `http://localhost:8080`.

## API

Every endpoint answers with the state of the order's case (from `WorkflowEngine.caseInfo`) and the
main process variables. Amounts are in cents.

### Sample orders

```bash
curl -X POST http://localhost:8080/api/orders/sample/vip            # discounted branch, 20% off
curl -X POST http://localhost:8080/api/orders/sample/corporate      # discounted branch, 15% off
curl -X POST http://localhost:8080/api/orders/sample/international  # standard branch, 50.00 shipping
curl -X POST http://localhost:8080/api/orders/sample/declined       # fails at processPayment
curl -X POST http://localhost:8080/api/orders/sample/backorder      # pends at checkInventory
```

VIP:

```json
{"orderId": "ORD-306900ab", "caseStatus": "COMPLETED", "workBasket": null, "pendingStep": null, "error": null,
 "customerType": "VIP", "totalCents": 132500, "discountCents": 26500, "finalAmountCents": 106000,
 "shippingCents": 1000, "chargedCents": 107000, "transactionId": "TXN-ORD-306900ab",
 "trackingNumber": "TRACK-ORD-306900ab", "confirmationSent": true}
```

Declined:

```json
{"orderId": "ORD-83f5a794", "caseStatus": "FAILED", "workBasket": "workflow_error",
 "pendingStep": "processPayment", "error": "Payment method not supported: CRYPTOCURRENCY", ...}
```

### Backorder: pend and resume

```bash
curl -X POST http://localhost:8080/api/orders/sample/backorder
# {"orderId": "ORD-9360e712", "caseStatus": "PENDING", "workBasket": "backorder", "pendingStep": "checkInventory", ...}

curl -X POST http://localhost:8080/api/orders/ORD-9360e712/restock
# {"orderId": "ORD-9360e712", "caseStatus": "COMPLETED", ...}
```

`restock` calls `resumeWorkflow(orderId, Map.of("restocked", true))`: the variable is merged into
the case, then `checkInventoryTask` runs again (it returned `pendAndRetry`) and the case continues.

### Read an order

```bash
curl http://localhost:8080/api/orders/ORD-9360e712
```

### Custom order

```bash
curl -X POST http://localhost:8080/api/orders \
  -H "Content-Type: application/json" \
  -d '{
    "customerId": "CUST-123",
    "customerEmail": "customer@example.com",
    "customerType": "REGULAR",
    "promoCode": "WELCOME",
    "items": [
      {"productId": "PROD-001", "productName": "Laptop", "quantity": 1,
       "unitPrice": 1200.00, "inStock": true, "warehouseLocation": "Warehouse-A"}
    ],
    "totalAmount": 1200.00,
    "shippingAddress": "123 Main St, City, Country",
    "paymentMethod": "CREDIT_CARD",
    "requiresGiftWrap": false,
    "international": false
  }'
```

## Implementation

### Definition with a route

```java
List<WorkflowNode> nodes = new ArrayList<>();
nodes.add(task("validateOrder", "validateOrderTask", "customerType"));
nodes.add(route("customerType", "customerTypeRoute", Map.of(
        "discounted", "applyDiscount",
        "standard", "checkInventory")));
nodes.add(task("applyDiscount", "applyDiscountTask", "checkInventory"));
nodes.add(task("checkInventory", "checkInventoryTask", "reserveInventory"));
// ... up to
nodes.add(task("sendConfirmation", "sendConfirmationEmailTask", "end"));

WorkflowDefinition definition = workflowEngine.buildDefinitionFromNodes(nodes);
workflowEngine.startWorkflow(order.getOrderId(), definition, variables);
```

`task(...)` / `route(...)` are small helpers in `ComplexOrderWorkflowService` that fill a
`WorkflowNode` (name, component bean, next step; type `S_ROUTE` and branches for the route). The
first node becomes the `start` step; `end` ends the case.

### Tasks

Tasks are singleton beans shared by every order, so they read inputs from and write outputs to the
process variables (names in `OrderVariables`):

```java
@Task("applyDiscountTask")
public class ApplyDiscountTask implements ContextualTask {

    @Override
    public TaskResponse execute(WorkflowContext ctx) {
        long total = cents(ctx, TOTAL_CENTS);
        int percent = switch (string(ctx, CUSTOMER_TYPE)) {
            case "VIP" -> 20;
            case "CORPORATE" -> 15;
            default -> 10; // promo code
        };
        long discount = total * percent / 100;
        Variables.set(ctx, DISCOUNT_CENTS, discount);
        Variables.set(ctx, FINAL_AMOUNT_CENTS, total - discount);
        return StepResponses.proceed();
    }
}
```

The order is converted to simple variables when the case starts: strings, `Long` amounts in cents,
booleans, and the items as a list of maps.

### Route

```java
@Route("customerTypeRoute")
public class CustomerTypeRoute implements ContextualRoute {

    @Override
    public RouteResponse execute(WorkflowContext ctx) {
        String type = string(ctx, CUSTOMER_TYPE);
        String promo = string(ctx, PROMO_CODE);
        boolean discounted = "VIP".equals(type) || "CORPORATE".equals(type) || (promo != null && !promo.isBlank());
        return StepResponses.branch(discounted ? "discounted" : "standard");
    }
}
```

### Pend and failure

```java
return StepResponses.pendAndRetry("backorder");                       // resume reruns this step
return StepResponses.error("Payment method not supported: " + method); // case FAILED, error work basket
```

## Configuration

```yaml
workflow:
  runtime:
    threads: 0          # sequential routes only: run steps on the calling thread
  engines:
    - name: ecommerce-engine
      storage:
        type: memory
```

## Next steps

- Add a parallel route (`StepType.P_ROUTE` + a `P_JOIN` node) to reserve stock and compute shipping concurrently
- Switch the engine to `jdbc` storage so pending backorders survive a restart
- Add a `StepInterceptor` bean to record the step history of each order

## Related examples

- `exemple_simple_process_payement` — basic workflow
- `concurrent-workflow-execution` — concurrent processing over several engines

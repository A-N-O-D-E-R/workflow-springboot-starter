package com.anode.workflow.example.complex.task;

import com.anode.workflow.entities.workflows.WorkflowContext;
import com.anode.workflow.spring.autoconfigure.runtime.Variables;

import java.util.List;
import java.util.Map;

/**
 * Names of the process variables of an order case, and typed accessors.
 *
 * <p>Tasks are singleton beans shared by every case: they keep no state and exchange data only
 * through these variables. Amounts are in cents ({@code Long}), items are maps.
 */
public final class OrderVariables {

    public static final String CUSTOMER_ID = "customerId";
    public static final String CUSTOMER_EMAIL = "customerEmail";
    public static final String CUSTOMER_TYPE = "customerType";
    public static final String ITEMS = "items";
    public static final String TOTAL_CENTS = "totalCents";
    public static final String SHIPPING_ADDRESS = "shippingAddress";
    public static final String PAYMENT_METHOD = "paymentMethod";
    public static final String GIFT_WRAP = "giftWrap";
    public static final String INTERNATIONAL = "international";
    public static final String PROMO_CODE = "promoCode";
    public static final String RESTOCKED = "restocked";

    // outputs of the tasks
    public static final String DISCOUNT_CENTS = "discountCents";
    public static final String FINAL_AMOUNT_CENTS = "finalAmountCents";
    public static final String SHIPPING_CENTS = "shippingCents";
    public static final String CHARGED_CENTS = "chargedCents";
    public static final String TRANSACTION_ID = "transactionId";
    public static final String TRACKING_NUMBER = "trackingNumber";
    public static final String CONFIRMATION_SENT = "confirmationSent";

    private OrderVariables() {}

    public static String string(WorkflowContext ctx, String name) {
        Object value = Variables.get(ctx, name);
        return value == null ? null : value.toString();
    }

    public static long cents(WorkflowContext ctx, String name) {
        Object value = Variables.get(ctx, name);
        return value instanceof Number n ? n.longValue() : 0L;
    }

    public static boolean flag(WorkflowContext ctx, String name) {
        return Boolean.TRUE.equals(Variables.get(ctx, name));
    }

    /** Each item: productId, productName, quantity, unitPriceCents, inStock, warehouse. */
    @SuppressWarnings("unchecked")
    public static List<Map<String, Object>> items(WorkflowContext ctx) {
        Object value = Variables.get(ctx, ITEMS);
        return value instanceof List<?> list ? (List<Map<String, Object>>) list : List.of();
    }

    public static String money(long cents) {
        return String.format("%d.%02d", cents / 100, Math.abs(cents % 100));
    }
}

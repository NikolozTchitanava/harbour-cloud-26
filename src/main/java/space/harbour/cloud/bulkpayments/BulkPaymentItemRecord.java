package space.harbour.cloud.bulkpayments;

import space.harbour.cloud.payments.CoffeeType;
import space.harbour.cloud.payments.PaymentRequest;

import java.math.BigDecimal;

/**
 * Durable item status stored in the relational control shard.
 */
public record BulkPaymentItemRecord(
		String requestId,
		int itemIndex,
		String idempotencyKey,
		CoffeeType coffeeType,
		BigDecimal price,
		String currency,
		String loyaltyCardId,
		BulkPaymentItemStatus status,
		String paymentId,
		String errorMessage
) {

	PaymentRequest toPaymentRequest() {
		return new PaymentRequest(coffeeType, price, currency, loyaltyCardId);
	}
}

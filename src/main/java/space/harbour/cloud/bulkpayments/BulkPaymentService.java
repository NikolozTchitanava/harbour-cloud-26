package space.harbour.cloud.bulkpayments;

import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Accepts bulk payment requests, stores them durably, and schedules processing.
 */
@Service
public class BulkPaymentService {

	private final BulkPaymentRepository repository;
	private final BulkPaymentProcessor processor;
	private final Clock clock;

	public BulkPaymentService(
			BulkPaymentRepository repository,
			BulkPaymentProcessor processor,
			Clock clock) {
		this.repository = repository;
		this.processor = processor;
		this.clock = clock;
	}

	public BulkPaymentAcceptedResponse submit(String storeId, BulkPaymentRequest bulkRequest) {
		String requestId = UUID.randomUUID().toString();
		Instant now = clock.instant();
		List<BulkPaymentItemRecord> items = toRecords(requestId, bulkRequest.payments());
		BulkPaymentRequestRecord request = new BulkPaymentRequestRecord(
				requestId,
				storeId,
				BulkPaymentRequestStatus.PENDING,
				items.size(),
				0,
				0,
				now,
				now);

		repository.save(request, items);
		processor.processAsync(requestId);
		return new BulkPaymentAcceptedResponse(
				requestId,
				BulkPaymentRequestStatus.PENDING,
				items.size());
	}

	public Optional<BulkPaymentStatusResponse> status(String requestId) {
		return repository.findRequest(requestId)
				.map(request -> BulkPaymentStatusResponse.from(
						request, repository.findItems(requestId)));
	}

	private static List<BulkPaymentItemRecord> toRecords(
			String requestId,
			List<BulkPaymentItemRequest> requests) {
		List<BulkPaymentItemRecord> items = new ArrayList<>();
		for (int i = 0; i < requests.size(); i++) {
			BulkPaymentItemRequest request = requests.get(i);
			items.add(new BulkPaymentItemRecord(
					requestId,
					i,
					effectiveIdempotencyKey(requestId, i, request.idempotencyKey()),
					request.coffeeType(),
					request.price(),
					request.currency(),
					request.loyaltyCardId(),
					BulkPaymentItemStatus.PENDING,
					null,
					null));
		}
		return items;
	}

	private static String effectiveIdempotencyKey(String requestId, int itemIndex, String idempotencyKey) {
		if (idempotencyKey != null && !idempotencyKey.isBlank()) {
			return idempotencyKey;
		}
		return requestId + "-" + itemIndex;
	}
}

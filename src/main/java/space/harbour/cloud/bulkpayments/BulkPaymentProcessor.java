package space.harbour.cloud.bulkpayments;

import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import space.harbour.cloud.payments.PaymentService;

import java.time.Clock;
import java.util.concurrent.CompletableFuture;

/**
 * Background worker that creates one remote-system payment per bulk item.
 */
@Service
public class BulkPaymentProcessor {

	private final BulkPaymentRepository repository;
	private final RemotePaymentSystemClient remotePaymentSystem;
	private final Clock clock;

	public BulkPaymentProcessor(
			BulkPaymentRepository repository,
			RemotePaymentSystemClient remotePaymentSystem,
			Clock clock) {
		this.repository = repository;
		this.remotePaymentSystem = remotePaymentSystem;
		this.clock = clock;
	}

	@Async("bulkPaymentExecutor")
	public CompletableFuture<Void> processAsync(String requestId) {
		process(requestId);
		return CompletableFuture.completedFuture(null);
	}

	void process(String requestId) {
		BulkPaymentRequestRecord request = repository.findRequest(requestId).orElseThrow();
		repository.markProcessing(requestId, clock.instant());

		for (BulkPaymentItemRecord item : repository.findItems(requestId)) {
			if (item.status() != BulkPaymentItemStatus.PENDING) {
				continue;
			}
			try {
				PaymentService.RegistrationResult result = remotePaymentSystem.createPayment(
						request.storeId(),
						item.idempotencyKey(),
						item.toPaymentRequest());
				repository.markItemDone(requestId, item.itemIndex(), result.payment().paymentId());
			}
			catch (RuntimeException ex) {
				repository.markItemFailed(requestId, item.itemIndex(), ex.getMessage());
			}
		}

		repository.refreshRequestStatus(requestId, clock.instant());
	}
}

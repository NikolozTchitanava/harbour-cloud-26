package space.harbour.cloud.bulkpayments;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * Worker settings for asynchronous bulk payment processing.
 */
@Component
@ConfigurationProperties(prefix = "bulk-payments")
public class BulkPaymentProperties {

	private String remoteBaseUrl;

	private Duration remoteTimeout = Duration.ofSeconds(5);

	private int workerCorePoolSize = 2;

	private int workerMaxPoolSize = 4;

	public String getRemoteBaseUrl() {
		return remoteBaseUrl;
	}

	public void setRemoteBaseUrl(String remoteBaseUrl) {
		this.remoteBaseUrl = remoteBaseUrl;
	}

	public Duration getRemoteTimeout() {
		return remoteTimeout;
	}

	public void setRemoteTimeout(Duration remoteTimeout) {
		this.remoteTimeout = remoteTimeout;
	}

	public int getWorkerCorePoolSize() {
		return workerCorePoolSize;
	}

	public void setWorkerCorePoolSize(int workerCorePoolSize) {
		this.workerCorePoolSize = workerCorePoolSize;
	}

	public int getWorkerMaxPoolSize() {
		return workerMaxPoolSize;
	}

	public void setWorkerMaxPoolSize(int workerMaxPoolSize) {
		this.workerMaxPoolSize = workerMaxPoolSize;
	}
}

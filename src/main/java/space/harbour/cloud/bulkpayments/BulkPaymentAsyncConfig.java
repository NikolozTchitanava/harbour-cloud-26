package space.harbour.cloud.bulkpayments;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;

/**
 * Enables background processing for accepted bulk payment requests.
 */
@Configuration
@EnableAsync
public class BulkPaymentAsyncConfig {

	@Bean
	public Executor bulkPaymentExecutor(BulkPaymentProperties properties) {
		ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
		executor.setThreadNamePrefix("bulk-payments-");
		executor.setCorePoolSize(properties.getWorkerCorePoolSize());
		executor.setMaxPoolSize(properties.getWorkerMaxPoolSize());
		executor.initialize();
		return executor;
	}
}

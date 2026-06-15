package space.harbour.cloud.bulkpayments;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import space.harbour.cloud.payments.PaymentController;

import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
class BulkPaymentControllerTest {

	@Autowired
	private WebApplicationContext context;

	private MockMvc mockMvc() {
		return MockMvcBuilders.webAppContextSetup(context).build();
	}

	@Test
	void acceptsBulkRequestAndEventuallyMarksItDone() throws Exception {
		MockMvc mvc = mockMvc();
		String body = """
				{
				  "payments": [
				    {
				      "idempotencyKey": "bulk-key-1",
				      "coffeeType": "LATTE",
				      "price": 3.50,
				      "currency": "EUR",
				      "loyaltyCardId": "card-123"
				    },
				    {
				      "idempotencyKey": "bulk-key-2",
				      "coffeeType": "CAPPUCCINO",
				      "price": 4.00,
				      "currency": "EUR",
				      "loyaltyCardId": "card-456"
				    }
				  ]
				}
				""";

		MvcResult submit = mvc.perform(post("/api/v1/payment-batches")
						.header(PaymentController.STORE_ID_HEADER, "bulk-store-1")
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().isAccepted())
				.andExpect(jsonPath("$.requestId", notNullValue()))
				.andExpect(jsonPath("$.status").value("PENDING"))
				.andExpect(jsonPath("$.totalPayments").value(2))
				.andReturn();

		String requestId = JsonPath.read(submit.getResponse().getContentAsString(), "$.requestId");
		String statusBody = waitForTerminalStatus(mvc, requestId);

		org.junit.jupiter.api.Assertions.assertEquals("DONE", JsonPath.read(statusBody, "$.status"));
		org.junit.jupiter.api.Assertions.assertEquals(2, (Integer) JsonPath.read(statusBody, "$.donePayments"));
		org.junit.jupiter.api.Assertions.assertEquals(0, (Integer) JsonPath.read(statusBody, "$.failedPayments"));
		org.junit.jupiter.api.Assertions.assertNotNull(JsonPath.read(statusBody, "$.items[0].paymentId"));
		org.junit.jupiter.api.Assertions.assertNotNull(JsonPath.read(statusBody, "$.items[1].paymentId"));
	}

	@Test
	void rejectsEmptyBulkRequest() throws Exception {
		mockMvc().perform(post("/api/v1/payment-batches")
						.header(PaymentController.STORE_ID_HEADER, "bulk-store-empty")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"payments\":[]}"))
				.andExpect(status().isBadRequest());
	}

	@Test
	void unknownBulkRequestReturns404() throws Exception {
		mockMvc().perform(get("/api/v1/payment-batches/missing-request"))
				.andExpect(status().isNotFound());
	}

	private static String waitForTerminalStatus(MockMvc mvc, String requestId) throws Exception {
		for (int i = 0; i < 50; i++) {
			MvcResult result = mvc.perform(get("/api/v1/payment-batches/" + requestId))
					.andExpect(status().isOk())
					.andReturn();
			String body = result.getResponse().getContentAsString();
			String status = JsonPath.read(body, "$.status");
			if ("DONE".equals(status) || "FAILED".equals(status)) {
				return body;
			}
			Thread.sleep(100);
		}
		throw new AssertionError("Bulk request did not reach a terminal status");
	}
}

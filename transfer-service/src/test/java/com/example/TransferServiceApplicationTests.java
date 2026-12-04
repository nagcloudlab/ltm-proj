package com.example;

import org.junit.jupiter.api.Test;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.boot.test.context.SpringBootTest;

// "test": in-memory H2 and FakeAccountsClient instead of the shared DB and accounts-service
@ActiveProfiles("test")
@SpringBootTest
class TransferServiceApplicationTests {

	@Test
	void contextLoads() {
	}

}

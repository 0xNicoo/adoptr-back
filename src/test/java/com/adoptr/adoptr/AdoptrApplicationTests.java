package com.adoptr.adoptr;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = "auth.google.client-id=adoptr-test.apps.googleusercontent.com")
class AdoptrApplicationTests {

	@Test
	void contextLoads() {
	}

}

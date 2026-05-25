package backend;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class SpringBootApplicationTests {

	@Test
	void applicationClassIsPresent() {
		assertThat(SpringBootApplication.class).isNotNull();
	}

}

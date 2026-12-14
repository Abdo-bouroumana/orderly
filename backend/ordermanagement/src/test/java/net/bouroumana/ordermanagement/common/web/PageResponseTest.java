package net.bouroumana.ordermanagement.common.web;

import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class PageResponseTest {

	@Test
	void copiesContentAndPageNumbers() {
		// Second page (index 1) of size 3, out of 7 items in total
		var page = new PageImpl<>(List.of("d", "e", "f"), PageRequest.of(1, 3), 7);

		PageResponse<String> response = PageResponse.from(page);

		assertThat(response.content()).containsExactly("d", "e", "f");
		assertThat(response.page()).isEqualTo(1);
		assertThat(response.size()).isEqualTo(3);
		assertThat(response.totalElements()).isEqualTo(7);
		assertThat(response.totalPages()).isEqualTo(3);
	}

	@Test
	void emptyPageHasNoContentAndNoPages() {
		var page = new PageImpl<String>(List.of(), PageRequest.of(0, 20), 0);

		PageResponse<String> response = PageResponse.from(page);

		assertThat(response.content()).isEmpty();
		assertThat(response.totalElements()).isZero();
		assertThat(response.totalPages()).isZero();
	}

}

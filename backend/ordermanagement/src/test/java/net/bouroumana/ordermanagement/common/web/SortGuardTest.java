package net.bouroumana.ordermanagement.common.web;

import net.bouroumana.ordermanagement.common.error.BusinessException;
import net.bouroumana.ordermanagement.common.error.ErrorCode;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SortGuardTest {

	private static final Set<String> ALLOWED = Set.of("createdAt", "title");

	@Test
	void allowedFieldsPass() {
		Pageable pageable = PageRequest.of(0, 20, Sort.by("createdAt").descending().and(Sort.by("title")));

		assertThat(SortGuard.check(pageable, ALLOWED)).isSameAs(pageable);
	}

	@Test
	void noSortPasses() {
		Pageable pageable = PageRequest.of(0, 20);

		assertThat(SortGuard.check(pageable, ALLOWED)).isSameAs(pageable);
	}

	@Test
	void anyOtherFieldIsRefused() {
		Pageable pageable = PageRequest.of(0, 20, Sort.by("user.passwordHash"));

		BusinessException error = assertThrows(BusinessException.class,
				() -> SortGuard.check(pageable, ALLOWED));

		assertThat(error.getErrorCode()).isEqualTo(ErrorCode.INVALID_REQUEST);
		assertThat(error.getMessage()).contains("user.passwordHash");
	}

	@Test
	void oneForbiddenFieldAmongAllowedOnesIsRefused() {
		Pageable pageable = PageRequest.of(0, 20, Sort.by("createdAt", "status"));

		assertThrows(BusinessException.class, () -> SortGuard.check(pageable, ALLOWED));
	}

}

package net.bouroumana.ordermanagement.common.error;

import org.springframework.http.ProblemDetail;

import java.util.List;

/**
 * Builds the error body described in docs/api-contract.md (section 1.7).
 * Every error response of the API is created here, so they all have the same shape.
 */
public final class Problems {

    private Problems() {
    }

    public static ProblemDetail of(ErrorCode code, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(code.getStatus(), detail);
        problem.setTitle(code.getTitle());
        problem.setProperty("code", code.name());
        problem.setProperty("errors", List.of());
        return problem;
    }
}

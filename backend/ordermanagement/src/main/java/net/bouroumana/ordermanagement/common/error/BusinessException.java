package net.bouroumana.ordermanagement.common.error;

import lombok.Getter;

@Getter
public class BusinessException extends RuntimeException {
    private final ErrorCode errorCode;

    public BusinessException(ErrorCode code, String detail) {
        super(detail);
        this.errorCode = code;
    }

    public BusinessException(ErrorCode code) {
        super(code.getTitle());
        this.errorCode = code;
    }
}

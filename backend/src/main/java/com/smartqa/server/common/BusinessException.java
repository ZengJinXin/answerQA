package com.smartqa.server.common;

public class BusinessException extends RuntimeException {
    private static final long serialVersionUID = 1L;
    private final ResultCode resultCode;

    public BusinessException(ResultCode resultCode) {
        super(resultCode.getMessage());
        this.resultCode = resultCode;
    }

    public BusinessException(ResultCode resultCode, String detail) {
        super(detail);
        this.resultCode = resultCode;
    }

    public ResultCode getResultCode() {
        return resultCode;
    }
}

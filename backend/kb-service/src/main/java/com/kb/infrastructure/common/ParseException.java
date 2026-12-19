package com.kb.infrastructure.common;

/**
 * 文档解析失败时抛出的异常.
 *
 * @author forever-king
 */
public class ParseException extends RuntimeException {

    public ParseException(String message) {
        super(message);
    }

    public ParseException(String message, Throwable cause) {
        super(message, cause);
    }
}

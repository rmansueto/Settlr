package com.settlr.exception;

public class SessionNotFoundException extends RuntimeException {

  private final String code;

  public SessionNotFoundException(String code, String message) {
    super(message);
    this.code = code;
  }

  public String getCode() {
    return code;
  }
}

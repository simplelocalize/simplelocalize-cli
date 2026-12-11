package io.simplelocalize.cli.exception;

public class CheckFailedException extends RuntimeException
{
  public CheckFailedException(String message)
  {
    super(message);
  }
}

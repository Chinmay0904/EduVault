package com.studentrecords.exception;

/** PostgreSQL is unreachable, timed out, or the connection pool is exhausted. */
public class DatabaseUnavailableException extends ApplicationException {

    public DatabaseUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}

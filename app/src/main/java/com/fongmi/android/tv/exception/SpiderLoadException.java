package com.fongmi.android.tv.exception;

/** Spider (py/js/jar) failed to load; surfaced to the user via Notify.showError. */
public class SpiderLoadException extends RuntimeException {

    public SpiderLoadException(String message, Throwable cause) {
        super(message, cause);
    }
}

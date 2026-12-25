package com.example.library.exception;

import org.springframework.context.MessageSourceResolvable;

import java.util.Arrays;

/**
 * Base of the application's exceptions. Carries a key from messages*.properties instead of fixed text,
 * so {@code messageSource.getMessage(ex, locale)} gives the message in the client's language.
 * {@link #getMessage()} returns only the key, which makes it safe to log.
 */
public abstract class LocalizedException extends RuntimeException implements MessageSourceResolvable {

    private final String messageKey;
    private final String[] arguments;

    protected LocalizedException(String messageKey, Throwable cause, Object... arguments) {
        super(messageKey, cause);
        this.messageKey = messageKey;
        // As text, because MessageFormat would print the id 1234 as "1,234"
        this.arguments = Arrays.stream(arguments).map(String::valueOf).toArray(String[]::new);
    }

    public String getMessageKey() {
        return messageKey;
    }

    @Override
    public String[] getCodes() {
        return new String[] {messageKey};
    }

    @Override
    public Object[] getArguments() {
        return arguments.clone();
    }
}

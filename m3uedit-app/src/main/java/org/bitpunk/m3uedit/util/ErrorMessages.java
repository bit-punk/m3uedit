package org.bitpunk.m3uedit.util;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

/**
 * Describes errors in one line, with the causes that add something to the message, e.g. for the command-line mode,
 * which shows no stack traces without {@code --verbose}.
 */
public final class ErrorMessages {
    /**
     * Exceptions of the JDK whose name tells nothing more than their message.
     */
    private static final Set<Class<?>> GENERIC = Set.of(Exception.class, RuntimeException.class, IOException.class,
            UncheckedIOException.class, IllegalStateException.class, IllegalArgumentException.class,
            UnsupportedOperationException.class);

    private ErrorMessages() {
        // Utility class
    }

    /**
     * @return the description of the error and of its causes, e.g. {@code Could not read http://box/tv.m3u:
     * UnknownHostException: box}, in one line
     */
    public static String withCauses(Throwable throwable) {
        return String.join(": ", reasons(throwable));
    }

    /**
     * @return the descriptions of the error and of those of its causes that add something to the descriptions before
     * them, each in one line; wrapping exceptions without information of their own are skipped
     */
    public static List<String> reasons(Throwable throwable) {
        List<String> reasons = new ArrayList<>();
        Set<Throwable> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        Throwable current = UncaughtExceptionHandler.rootOfWrappers(throwable);
        while (current != null && seen.add(current)) {
            String message = current.getMessage() == null ? null : oneLine(current.getMessage());
            String reason = describe(current, message);
            if (reasons.isEmpty() || addsSomething(String.join(": ", reasons), reason, message)) {
                reasons.add(reason);
            }
            current = next(current);
        }
        return reasons;
    }

    private static Throwable next(Throwable throwable) {
        Throwable cause = throwable.getCause();
        return cause == null ? null : UncaughtExceptionHandler.rootOfWrappers(cause);
    }

    /**
     * @return false if the text already contains the reason of a cause, e.g. as Jackson and many plugins append the
     * message of the cause to their own ({@code …: message}); a short message only contained somewhere in the text
     * (e.g. the host {@code box} of {@code UnknownHostException: box} in a url) adds something
     */
    private static boolean addsSomething(String text, String reason, String message) {
        if (text.contains(reason)) {
            return false;
        }
        return message == null || message.isBlank() || !(text.endsWith(message) || text.contains(message + ": ")
                || text.contains(": " + message));
    }

    private static String describe(Throwable throwable, String message) {
        String name = throwable.getClass().getSimpleName();
        if (message == null || message.isBlank()) {
            return name;
        }
        // e.g. UnknownHostException or NoSuchFileException, whose message only names the host or the file
        boolean ofTheJdk = throwable.getClass().getName().startsWith("java.");
        return ofTheJdk && !GENERIC.contains(throwable.getClass()) ? name + ": " + message : message;
    }

    /**
     * @return the text with its line breaks (and the indentation after them) replaced by spaces
     */
    public static String oneLine(String text) {
        return text.strip().replaceAll("\\s*\\R\\s*", " ");
    }
}

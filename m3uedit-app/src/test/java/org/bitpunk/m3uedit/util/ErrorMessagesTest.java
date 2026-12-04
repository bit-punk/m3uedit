package org.bitpunk.m3uedit.util;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.spi.LoggingEvent;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.UnknownHostException;
import java.nio.file.NoSuchFileException;

import static org.assertj.core.api.Assertions.assertThat;

class ErrorMessagesTest {

    @Test
    void testCausesAddingSomethingAreAppended() {
        IOException error = new IOException("Could not read http://box/tv.m3u", new UnknownHostException("box"));

        assertThat(ErrorMessages.withCauses(error)).isEqualTo("Could not read http://box/tv.m3u: UnknownHostException: box");
    }

    @Test
    void testCausesWhoseMessageIsContainedAreLeftOut() {
        // like Jackson, whose messages contain the message of their cause
        IllegalStateException cause = new IllegalStateException("line 3 is broken");
        RuntimeException error = new RuntimeException("Cannot read the project: line 3 is broken", cause);

        assertThat(ErrorMessages.withCauses(error)).isEqualTo("Cannot read the project: line 3 is broken");
    }

    @Test
    void testCausesAppendedByTheMessageAreNotRepeated() {
        IOException cause = new java.io.FileNotFoundException("/storage/tv.m3u (Permission denied)");
        IOException error = new IOException("Could not write /storage/tv.m3u: " + cause.getMessage(), cause);

        assertThat(ErrorMessages.withCauses(error)).isEqualTo("Could not write /storage/tv.m3u: /storage/tv.m3u (Permission denied)");
    }

    @Test
    void testWrappersAreSkippedAndExceptionsOfTheJdkNamed() {
        Throwable error = new UncheckedIOException(new NoSuchFileException("/storage/tv.m3u"));

        assertThat(ErrorMessages.withCauses(error)).isEqualTo("NoSuchFileException: /storage/tv.m3u");
        assertThat(ErrorMessages.withCauses(new IOException("disk full"))).isEqualTo("disk full");
        assertThat(ErrorMessages.withCauses(new NullPointerException())).isEqualTo("NullPointerException");
    }

    @Test
    void testTheDescriptionIsInOneLine() {
        RuntimeException error = new RuntimeException("Could not resolve type id 'x'\n at [Source: (BufferedReader); line: 21]");

        assertThat(ErrorMessages.withCauses(error))
                .isEqualTo("Could not resolve type id 'x' at [Source: (BufferedReader); line: 21]");
    }

    @Test
    void testTheLogConverterAddsTheReasonsNotInTheMessage() {
        ExceptionReasonConverter converter = new ExceptionReasonConverter();
        Logger logger = new LoggerContext().getLogger("test");
        IOException error = new IOException("Could not read x", new UnknownHostException("box"));

        assertThat(converter.convert(event(logger, "Error reading input x", error)))
                .isEqualTo(": Could not read x: UnknownHostException: box");
        // the message of the exception is already part of the message of the event
        assertThat(converter.convert(event(logger, "Error reading input x: Could not read x", error)))
                .isEqualTo(": UnknownHostException: box");
        assertThat(converter.convert(event(logger, "no exception", null))).isEmpty();
    }

    private static LoggingEvent event(Logger logger, String message, Throwable error) {
        return new LoggingEvent(Logger.class.getName(), logger, Level.ERROR, message, error, null);
    }
}

package org.bitpunk.m3uedit.util;

import ch.qos.logback.classic.pattern.ThrowableHandlingConverter;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.classic.spi.IThrowableProxy;
import ch.qos.logback.classic.spi.ThrowableProxy;

import java.util.List;

/**
 * {@code %reason} of the short log pattern of the command-line mode (logback.xml): the reasons of the exception of a
 * log event in one line, without stack trace, e.g. {@code : Could not resolve type id 'x' … line: 21, column: 11}.
 * Reasons already contained in the message of the event are left out.
 */
public class ExceptionReasonConverter extends ThrowableHandlingConverter {

    @Override
    public String convert(ILoggingEvent event) {
        IThrowableProxy proxy = event.getThrowableProxy();
        if (proxy == null) {
            return "";
        }
        String message = event.getFormattedMessage() == null ? "" : event.getFormattedMessage();
        List<String> reasons = proxy instanceof ThrowableProxy throwableProxy
                ? ErrorMessages.reasons(throwableProxy.getThrowable())
                : List.of(proxy.getMessage() == null ? proxy.getClassName() : ErrorMessages.oneLine(proxy.getMessage()));
        List<String> added = reasons.stream().filter(reason -> !message.contains(reason)).toList();
        return added.isEmpty() ? "" : ": " + String.join(": ", added);
    }
}

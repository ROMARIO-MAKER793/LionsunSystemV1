package com.lionsun.testsupport;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.classic.spi.IThrowableProxy;
import ch.qos.logback.core.AppenderBase;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.LoggerFactory;
import static org.junit.jupiter.api.Assertions.*;

/** Captura mensajes, argumentos y throwables; nunca imprime los eventos al fallar. */
public final class CapturaLogs implements AutoCloseable {
    private final Logger root = (Logger) LoggerFactory.getLogger(Logger.ROOT_LOGGER_NAME);
    private final Level previous = root.getLevel();
    private final List<ILoggingEvent> events = new ArrayList<>();
    private final AppenderBase<ILoggingEvent> appender = new AppenderBase<>() {
        @Override protected void append(ILoggingEvent event) {
            event.prepareForDeferredProcessing();
            synchronized (events) { events.add(event); }
        }
    };

    public CapturaLogs(Level level) {
        appender.setContext(root.getLoggerContext());
        appender.start();
        root.addAppender(appender);
        root.setLevel(level);
    }

    public void limpiar() { synchronized (events) { events.clear(); } }

    public void verificarAusencia(List<String> secrets) {
        synchronized (events) {
            for (var event : events) {
                verificarTexto(event.getMessage(), secrets);
                verificarTexto(event.getFormattedMessage(), secrets);
                verificarTexto(String.valueOf(event.getMDCPropertyMap()), secrets);
                verificarTexto(String.valueOf(event.getKeyValuePairs()), secrets);
                if (event.getArgumentArray() != null) {
                    for (Object argument : event.getArgumentArray()) {
                        assertFalse(argument instanceof org.springframework.web.bind.MethodArgumentNotValidException,
                                "Una excepción de validación llegó como argumento de logging");
                        assertFalse(argument instanceof org.springframework.validation.Errors,
                                "Un BindingResult llegó como argumento de logging");
                        verificarTexto(String.valueOf(argument), secrets);
                    }
                }
                verificarThrowable(event.getThrowableProxy(), secrets);
            }
        }
    }

    public boolean contiene(String text) {
        synchronized (events) { return events.stream().anyMatch(e -> e.getFormattedMessage().contains(text)); }
    }

    private static void verificarThrowable(IThrowableProxy proxy, List<String> secrets) {
        if (proxy == null) return;
        verificarTexto(proxy.getMessage(), secrets);
        verificarThrowable(proxy.getCause(), secrets);
        if (proxy.getSuppressed() != null)
            for (var suppressed : proxy.getSuppressed()) verificarThrowable(suppressed, secrets);
    }

    private static void verificarTexto(String text, List<String> secrets) {
        if (text == null) return;
        for (String secret : secrets)
            assertFalse(text.contains(secret), "Se detectó un marcador sensible en un evento de logging");
    }

    @Override public void close() {
        root.setLevel(previous);
        root.detachAppender(appender);
        appender.stop();
    }
}

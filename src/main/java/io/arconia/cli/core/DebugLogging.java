package io.arconia.cli.core;

import java.nio.charset.StandardCharsets;
import java.util.List;

import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.encoder.PatternLayoutEncoder;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.ConsoleAppender;
import ch.qos.logback.core.joran.spi.ConsoleTarget;
import org.slf4j.ILoggerFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.logging.LogLevel;
import org.springframework.boot.logging.LoggingSystem;

/**
 * Turns on the diagnostic logs produced by the CLI and the libraries it uses.
 * <p>
 * Diagnostic logs are off by default. When enabled, they are written to the
 * standard error, so that the standard output only carries the results of a command.
 */
public final class DebugLogging {

    /**
     * The loggers providing useful information when troubleshooting the CLI.
     */
    private static final List<String> DEBUG_LOGGERS = List.of("io.arconia", "land.oras");

    private static final String APPENDER_NAME = "STDERR";
    private static final String PATTERN = "%d{HH:mm:ss.SSS} %-5level %logger{36} : %msg%n";

    private DebugLogging() {}

    /**
     * Enables diagnostic logs: debug level for the CLI and the OCI registry client,
     * warnings and errors for everything else.
     */
    public static void enable() {
        addStandardErrorAppender();

        LoggingSystem loggingSystem = LoggingSystem.get(DebugLogging.class.getClassLoader());
        loggingSystem.setLogLevel(LoggingSystem.ROOT_LOGGER_NAME, LogLevel.WARN);
        DEBUG_LOGGERS.forEach(logger -> loggingSystem.setLogLevel(logger, LogLevel.DEBUG));

        LoggerFactory.getLogger(DebugLogging.class).debug("Arconia CLI {} (Java {}, {} {})", CliVersion.VALUE,
                System.getProperty("java.version"), System.getProperty("os.name"), System.getProperty("os.arch"));
    }

    private static void addStandardErrorAppender() {
        ILoggerFactory loggerFactory = LoggerFactory.getILoggerFactory();
        if (!(loggerFactory instanceof LoggerContext context)) {
            return;
        }

        var rootLogger = context.getLogger(Logger.ROOT_LOGGER_NAME);
        if (rootLogger.getAppender(APPENDER_NAME) != null) {
            return;
        }

        var encoder = new PatternLayoutEncoder();
        encoder.setContext(context);
        encoder.setPattern(PATTERN);
        encoder.setCharset(StandardCharsets.UTF_8);
        encoder.start();

        var appender = new ConsoleAppender<ILoggingEvent>();
        appender.setContext(context);
        appender.setName(APPENDER_NAME);
        appender.setTarget(ConsoleTarget.SystemErr.getName());
        appender.setEncoder(encoder);
        appender.start();

        rootLogger.addAppender(appender);
    }

}

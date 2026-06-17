/**
 * @file        ADBDStarterRunner.java
 * @brief       Implements ADBDStarterRunner class.
 */
package com.fbcti.sanbot.adbdstarter;

import android.util.Log;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

/**
 * Executes the adbd enablement workflow directly through @c /system/bin/sh.
 *
 * The helper builds a small shell script in memory, runs it in a child process, and converts the
 * shell output into a structured success or error result for MainActivity.
 *
 * @version     1.0.001
 * @date        17 Jun 2026
 * @author      Ferry Blaazer
 * @copyright   2026 FBCTI
 */
final class ADBDStarterRunner {
    private static final String TAG = "SanbotADBDStarter"; ///< Logcat tag.

    /**
     * Private constructor preventing utility class instantiation.
     */
    private ADBDStarterRunner() {
    }

    /**
     * Runs the shell command sequence and parses the first result line.
     *
     * The shell process is started, data is read from the @c stdout and @c stderr output streams.
     * If the first line on @c stdout starts with @e OK| the process is assumed to have completed
     * successfully, in all other cases it is assumed to have failed.
     *
     * @param   localIpAddress     local IPv4 address to show in the success message
     *
     * @return  structured success or failure information for the UI layer
     *
     * @throws  IOException if the shell process cannot be started or read
     */
    static ExecutionResult execute(String localIpAddress) throws IOException {
        String displayHost = localIpAddress == null ? "unknown-ip" : localIpAddress;
        Log.i(TAG, "Executing ADBD shell workflow. displayHost=" + displayHost + ", port=5555.");

        // Executes the ADBD start process.
        Process process = new ProcessBuilder("/system/bin/sh", "-c", buildScript(localIpAddress))
            .redirectErrorStream(false)
            .start();

        // Start reading process output and error.
        String stdout = readBytes(process.getInputStream());
        String stderr = readBytes(process.getErrorStream());

        // Waits until process completes.
        try {
            process.waitFor();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Shell execution was interrupted.", e);
        }
        int exitCode = process.exitValue();
        Log.i(TAG, "ADBD shell workflow process finished. exitCode=" + exitCode);

        // Get data from output stream.
        String resultLine = firstNonEmptyLine(stdout);
        String errorLine = firstNonEmptyLine(stderr);
        if (resultLine != null) {
            Log.i(TAG, "ADBD shell workflow stdout: " + resultLine);
        }
        if (errorLine != null) {
            Log.w(TAG, "ADBD shell workflow stderr: " + errorLine);
        }
        if (resultLine != null) {
            if (resultLine.startsWith("OK|")) {
                Log.i(TAG, "ADBD shell workflow validation succeeded.");
                return new ExecutionResult(true, resultLine.substring(3));
            }
            if (resultLine.startsWith("ERROR|")) {
                Log.w(TAG, "ADBD shell workflow validation failed.");
                return new ExecutionResult(false, resultLine.substring(6));
            }
        }

        // Get data from error stream.
        String details = errorLine;
        if (details == null) {
            details = resultLine;
        }
        if (details == null) {
            details = "Shell command finished without a result.";
        }
        Log.w(TAG, "ADBD shell workflow finished without a structured result: " + details);
        return new ExecutionResult(false, details);
    }

    /***********************************************************************************************
     * PRIVATE METHODS
     **********************************************************************************************/

    /**
     * Builds the shell script that reconfigures and validates adb daemon.
     *
     * This method just builds the shell script to execute. It sets the adb daemon port, stops the
     * @e adbd process if already running, starts the @e adbd process, and uses @e netstat to check
     * if the configured port is opened.
     *
     * @param   localIpAddress     local IPv4 address to show in the success message
     *
     * @return  shell script result
     *
     * If the shell script was successfully executed the result starts with @e OK| if the ADB daemon
     * was started, or @e ERROR| if it failed to start.
     */
    private static String buildScript(String localIpAddress) {
        String displayHost = localIpAddress == null ? "unknown-ip" : localIpAddress;
        return "PORT=5555\n"
                + "IP_ADDR=" + shellQuote(displayHost) + "\n"
                + "setprop service.adb.tcp.port $PORT\n"
                + "SET_RESULT=$?\n"
                + "stop adbd\n"
                + "STOP_RESULT=$?\n"
                + "start adbd\n"
                + "START_RESULT=$?\n"
                + "sleep 3\n"
                + "ADBD_RUNNING=0\n"
                + "if ps | grep '[/]sbin/adbd' >/dev/null 2>&1; then\n"
                + "  ADBD_RUNNING=1\n"
                + "fi\n"
                + "PORT_LISTENING=0\n"
                + "if netstat -tnl 2>/dev/null | grep ':5555' >/dev/null 2>&1; then\n"
                + "  PORT_LISTENING=1\n"
                + "elif netstat -l 2>/dev/null | grep ':5555' >/dev/null 2>&1; then\n"
                + "  PORT_LISTENING=1\n"
                + "fi\n"
                + "if [ \"$ADBD_RUNNING\" = \"1\" ] && [ \"$PORT_LISTENING\" = \"1\" ]; then\n"
                + "  echo \"OK|ADB now running on ${IP_ADDR}:5555\"\n"
                + "else\n"
                + "  ERROR_MSG=\"ADB restart failed\"\n"
                + "  if [ \"$SET_RESULT\" != \"0\" ]; then ERROR_MSG=\"$ERROR_MSG; setprop failed ($SET_RESULT)\"; fi\n"
                + "  if [ \"$STOP_RESULT\" != \"0\" ]; then ERROR_MSG=\"$ERROR_MSG; stop adbd failed ($STOP_RESULT)\"; fi\n"
                + "  if [ \"$START_RESULT\" != \"0\" ]; then ERROR_MSG=\"$ERROR_MSG; start adbd failed ($START_RESULT)\"; fi\n"
                + "  if [ \"$ADBD_RUNNING\" != \"1\" ]; then ERROR_MSG=\"$ERROR_MSG; /sbin/adbd not running\"; fi\n"
                + "  if [ \"$PORT_LISTENING\" != \"1\" ]; then ERROR_MSG=\"$ERROR_MSG; port 5555 is not listening\"; fi\n"
                + "  echo \"ERROR|$ERROR_MSG\"\n"
                + "fi\n";
    }

    /**
     * Converts a string to a shell-safe single-quoted literal.
     *
     * @param   value       string value to quote
     *
     * @return  quoted string safe for insertion into a shell script
     */
    private static String shellQuote(String value) {
        return "'" + value.replace("'", "'\"'\"'") + "'";
    }

    /**
     * Reads an entire process stream into a UTF-8 string.
     *
     * @param   stream      process stdout or stderr
     *
     * @return  full stream contents
     *
     * @throws  IOException if the stream cannot be read
     */
    private static String readBytes(InputStream stream) throws IOException {
        StringBuilder builder = new StringBuilder();
        BufferedReader reader = new BufferedReader(
                new InputStreamReader(stream, StandardCharsets.UTF_8));
        String line;
        while ((line = reader.readLine()) != null) {
            builder.append(line).append('\n');
        }
        return builder.toString();
    }

    /**
     * Returns the first non-empty line from shell output.
     *
     * @param   text        raw process output
     *
     * @return  first meaningful line, or @c null if none exists
     */
    private static String firstNonEmptyLine(String text) {
        if (text == null) {
            return null;
        }

        String[] lines = text.split("\\r?\\n");
        for (String line : lines) {
            String trimmed = line.trim();
            if (!trimmed.isEmpty()) {
                return trimmed;
            }
        }
        return null;
    }

    /***********************************************************************************************
     * CLASSES
     **********************************************************************************************/

    /**
     * Immutable result returned to the activity after shell execution.
     */
    static final class ExecutionResult {
        final boolean success; ///< Flag specifying if shell execution succeeded.
        final String message;  ///< User-facing result or error message.

        /**
         * Constructs a shell execution result.
         *
         * @param   success     flag specifying if shell execution succeeded
         * @param   message     user-facing result or error message
         */
        ExecutionResult(boolean success, String message) {
            this.success = success;
            this.message = message;
        }
    }
}

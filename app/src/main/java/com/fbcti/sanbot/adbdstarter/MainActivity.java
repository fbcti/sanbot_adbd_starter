/**
 * @file        MainActivity.java
 * @brief       Implements MainActivity class.
 */
package com.fbcti.sanbot.adbdstarter;

import android.content.DialogInterface;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import android.support.v7.app.AlertDialog;
import android.support.v7.app.AppCompatActivity;

import java.io.IOException;

/**
 * Provides ADBD starter window.
 *
 * This activity allows the user to start the Android debug bridge daemon on TCP port 5555. If
 * the activity is launched with the @c silent intent extra set to @c true, it runs the command
 * without showing the user interface and closes itself after execution.
 *
 * @version     1.0.001
 * @date        17 Jun 2026
 * @author      Ferry Blaazer
 * @copyright   2026 FBCTI
 */
public class MainActivity extends AppCompatActivity {

    private static final String TAG = "SanbotADBDStarter"; ///< Logcat tag.
    private static final String EXTRA_SILENT = "silent"; ///< Intent extra enabling silent mode.

    private TextView statusTextView; ///< Text view showing command status.
    private Button runButton;        ///< Button starting ADB daemon manually.

    /**
     * @name    Activity Callbacks
     *
     * These callbacks override methods implemented by the Android @c AppCompatActivity class.
     */
    /** @{ */

    /**
     * Called when activity is created.
     *
     * The method checks if the activity was launched in silent mode. In silent mode no layout is
     * shown and the ADB daemon command is executed immediately. In normal mode the user interface
     * is initialized and the manual start button is connected to the command runner.
     *
     * @param   savedInstanceState      last saved state of activity
     */
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        boolean silentStart = isSilentStart();
        logApplicationStart(silentStart);
        if (silentStart) {
            Log.i(TAG, "Silent start requested; moving task to background and starting ADBD workflow.");
            moveTaskToBack(true);
            runSilentCommandAndFinish();
            return;
        }

        Log.i(TAG, "Manual UI start requested.");
        setContentView(R.layout.activity_main);

        statusTextView = findViewById(R.id.status);
        runButton = findViewById(R.id.run_button);

        runButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Log.i(TAG, "Manual start button pressed.");
                runCommand();
            }
        });

        updateStatus(getString(R.string.ready_message));
    }

    /** @} */

    /***********************************************************************************************
     * PRIVATE METHODS
     **********************************************************************************************/

    /**
     * Checks if the app was launched in silent mode.
     *
     * @return  @c true if the launch intent contains @c silent=true
     */
    private boolean isSilentStart() {
        return getIntent() != null && getIntent().getBooleanExtra(EXTRA_SILENT, false);
    }

    /**
     * Writes a startup line to Logcat containing the app name and version number.
     *
     * @param   silentStart     @c true when launched through the silent startup path
     */
    private void logApplicationStart(boolean silentStart) {
        String launchMode = silentStart ? "automatic" : "manual";
        Log.i(TAG, getString(R.string.app_name)
                + " v"
                + BuildConfig.VERSION_NAME
                + " started ("
                + launchMode
                + ").");
    }

    /**
     * Executes the ADB restart workflow silently and closes the activity.
     *
     * The shell workflow is executed on a background thread. The result is only written to Logcat;
     * no dialog, toast, or status text is shown.
     */
    private void runSilentCommandAndFinish() {
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    Log.i(TAG, "Silent ADBD workflow started.");
                    String ipAddress = NetworkState.resolveLocalIpv4Address(MainActivity.this);
                    Log.i(TAG, "Silent ADBD workflow resolved local IP: "
                            + (ipAddress == null ? "unknown-ip" : ipAddress));
                    ADBDStarterRunner.ExecutionResult result = ADBDStarterRunner.execute(ipAddress);
                    if (result.success) {
                        Log.i(TAG, "Silent ADBD workflow succeeded: " + result.message);
                    } else {
                        Log.w(TAG, "Silent ADBD workflow failed: " + result.message);
                    }
                } catch (IOException e) {
                    Log.w(TAG, "Silent ADB restart failed.", e);
                } finally {
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            Log.i(TAG, "Silent ADBD workflow finished; closing activity.");
                            finish();
                        }
                    });
                }
            }
        }, "SanbotADBDStarterSilentStart").start();
    }

    /**
     * Executes the ADB restart workflow without blocking the UI thread.
     *
     * The start button is disabled while the command runs. When the command completes, the
     * resulting status is displayed on the UI thread.
     */
    private void runCommand() {
        Log.i(TAG, "Manual ADBD workflow started.");
        runButton.setEnabled(false);
        updateStatus(getString(R.string.command_running));

        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    String ipAddress = NetworkState.resolveLocalIpv4Address(MainActivity.this);
                    Log.i(TAG, "Manual ADBD workflow resolved local IP: "
                            + (ipAddress == null ? "unknown-ip" : ipAddress));
                    final ADBDStarterRunner.ExecutionResult result = ADBDStarterRunner.execute(ipAddress);
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            runButton.setEnabled(true);
                            String message = result.message;
                            updateStatus(message);
                            if (result.success) {
                                Log.i(TAG, "Manual ADBD workflow succeeded: " + message);
                                showSuccessDialog(message);
                            } else {
                                Log.w(TAG, "Manual ADBD workflow failed: " + message);
                                showToast(getString(R.string.command_failed_short));
                            }
                        }
                    });
                } catch (final IOException e) {
                    Log.w(TAG, "Manual ADBD workflow failed with exception.", e);
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            runButton.setEnabled(true);
                            updateStatus(getString(R.string.command_failed, e.getMessage()));
                            showToast(getString(R.string.command_failed_short));
                        }
                    });
                }
            }
        }).start();
    }

    /**
     * Displays the final success message in a modal dialog.
     *
     * After the user acknowledges the result, the activity is closed.
     *
     * @param   message     user-facing verification text returned by the shell runner
     */
    private void showSuccessDialog(String message) {
        new AlertDialog.Builder(this)
                .setTitle(R.string.success_title)
                .setMessage(message)
                .setPositiveButton(android.R.string.ok, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        finish();
                    }
                })
                .show();
    }

    /**
     * Updates the persistent status text shown on the main screen.
     *
     * @param   message     text to display to the user
     */
    private void updateStatus(String message) {
        statusTextView.setText(message);
    }

    /**
     * Shows a short transient message for errors that do not need a dialog.
     *
     * @param   message     text to display to the user
     */
    private void showToast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }
}

# Sanbot ADBD Starter

* Starts Android Debugger Bridge deamon on boot *

** This application is now obsolete. Use Sambot Startup Manager instead. **

#### Build And Install

Build the release APK:

```bat
gradlew.bat app:assembleRelease
```

The release APK is written to:

```text
app\build\outputs\apk\release\Sanbot ADBD Starter-1.0.001-release.apk
```

Install and open it on a robot:

```bat
install-and-start.bat 10.30.12.134:5555
```

If no device address is supplied, `install-and-start.bat` uses `10.30.12.134:5555`.

#### Using The App

The Sanbot ADBD Starter app creates and executes an in-memory shell script to start the Android
Debug Bridge daemon (`adbd`). This allows external systems to connect to the Sanbot robot and
install applications, inspect real-time system logs, access an Android shell etc.

The shell script executes:

- `setprop service.adb.tcp.port 5555`
- `stop adbd`
- `start adbd`

After executing these commands the app waits for three seconds and then checks

- whether `/sbin/adbd` is running
- whether port `5555` is listening

If both are true the ADBD daemon is active.

The in-memory script writes the result to `stdout`:

- `OK|ADB now running on <ip>:5555`

If either check fails, it writes:

- `ERROR|...`

If the script does not run, an error is written to `stderr`.

A pop-up window shows if `adbd` was successfully started.

## Build

1. Open this project folder in Android Studio 4.1.
2. Let Gradle sync.
3. Build or install the `app` module.


#### Logs

Watch ADBD Starter logs:

```bat
adb -s 10.30.12.134:5555 logcat -s SanbotADBDStarter
```
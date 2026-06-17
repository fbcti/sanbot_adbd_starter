/**
 * @file        NetworkState.java
 * @brief       Implements NetworkState class.
 */
package com.fbcti.sanbot.adbdstarter;

import android.content.Context;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.util.Log;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.SocketException;
import java.util.Collections;

/**
 * Resolves local IPv4 information.
 *
 * The class first asks Android's Wi-Fi manager for the current Wi-Fi address. If that is not
 * available, it scans the network interfaces and returns the first non-loopback IPv4 address.
 *
 * @version     1.0.001
 * @date        17 Jun 2026
 * @author      Ferry Blaazer
 * @copyright   2026 FBCTI
 */
final class NetworkState {
    private static final String TAG = "SanbotADBDStarter"; ///< Logcat tag.

    /**
     * Private constructor preventing utility class instantiation.
     */
    private NetworkState() {
    }

    /**
     * Resolves a local IPv4 address.
     *
     * @param   context     Android context used to access system services
     *
     * @return  IPv4 address string, or @c null if no address can be determined
     */
    static String resolveLocalIpv4Address(Context context) {
        Log.i(TAG, "Resolving local IPv4 address.");
        String wifiAddress = resolveWifiIpv4Address(context);
        if (wifiAddress != null) {
            return wifiAddress;
        }

        try {
            for (NetworkInterface networkInterface : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!networkInterface.isUp() || networkInterface.isLoopback()) {
                    continue;
                }
                for (InetAddress address : Collections.list(networkInterface.getInetAddresses())) {
                    if (address instanceof Inet4Address && !address.isLoopbackAddress()) {
                        return address.getHostAddress();
                    }
                }
            }
        } catch (SocketException e) {
            Log.w(TAG, "Unable to inspect network interfaces.", e);
            return null;
        }
        Log.w(TAG, "No non-loopback local IPv4 address found.");
        return null;
    }

    /**
     * Resolves the Wi-Fi IPv4 address.
     *
     * @param   context     Android context used to access the Wi-Fi service
     *
     * @return  Wi-Fi IPv4 address string, or @c null if Wi-Fi has no address
     */
    private static String resolveWifiIpv4Address(Context context) {
        WifiManager wifiManager =
                (WifiManager) context.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
        if (wifiManager == null) {
            Log.w(TAG, "Wi-Fi manager is unavailable.");
            return null;
        }

        WifiInfo wifiInfo = wifiManager.getConnectionInfo();
        if (wifiInfo == null) {
            Log.w(TAG, "Wi-Fi connection info is unavailable.");
            return null;
        }

        int ipAddress = wifiInfo.getIpAddress();
        if (ipAddress == 0) {
            Log.i(TAG, "Wi-Fi does not currently report an IPv4 address.");
            return null;
        }

        return String.format(
                "%d.%d.%d.%d",
                ipAddress & 0xff,
                (ipAddress >> 8) & 0xff,
                (ipAddress >> 16) & 0xff,
                (ipAddress >> 24) & 0xff);
    }
}

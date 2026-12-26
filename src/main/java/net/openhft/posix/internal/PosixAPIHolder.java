/*
 * Copyright 2013-2025 chronicle.software; SPDX-License-Identifier: Apache-2.0
 */
package net.openhft.posix.internal;

import jnr.ffi.Platform;
import net.openhft.posix.PosixAPI;
import net.openhft.posix.internal.jnr.JNRPosixAPI;
import net.openhft.posix.internal.jnr.WinJNRPosixAPI;
import net.openhft.posix.internal.jna.WinJNAPosixAPI;
import net.openhft.posix.internal.noop.NoOpPosixAPI;

/**
 * Holds the selected {@link PosixAPI} provider for this JVM.
 * <p>The fallback order is {@code JNRPosixAPI},
 * {@code WinJNRPosixAPI} then {@code NoOpPosixAPI}.</p>
 */
public class PosixAPIHolder {
    /** Selected provider instance once initialised. */
    public static volatile PosixAPI POSIX_API;

    /**
     * Loads the fastest compatible provider into {@link #POSIX_API}.
     * Not thread-safe while {@link #POSIX_API} is {@code null}.
     * Providers are tried in the order {@code JNRPosixAPI},
     * {@code WinJNRPosixAPI} then {@code NoOpPosixAPI}
     * (see POSIX-FN-002).
     */
    public static synchronized void loadPosixApi() {
        if (POSIX_API != null)
            return;

        String requested = System.getProperty("chronicle.posix.provider", "auto");
        if (!"auto".equals(requested)) {
            if ("noop".equals(requested)) {
                useNoOpPosixApi();
                return;
            }
            if ("jnr".equals(requested)) {
                POSIX_API = Platform.getNativePlatform().isUnix()
                        ? new JNRPosixAPI()
                        : new WinJNRPosixAPI();
            } else if ("jna".equals(requested)) {
                POSIX_API = new WinJNAPosixAPI();
            } else {
                throw new IllegalArgumentException("Unknown POSIX provider: " + requested);
            }
            return;
        }

        PosixAPI posixAPI;
        try {
            // Check if the native platform is Unix and load the appropriate API
            posixAPI = Platform.getNativePlatform().isUnix()
                    ? new JNRPosixAPI()
                    : new WinJNRPosixAPI();
        } catch (Throwable t) {
            // Fallback to NoOpPosixAPI if an error occurs
            posixAPI = new NoOpPosixAPI(t.toString());
        }
        POSIX_API = posixAPI;
    }

    /**
     * Switches {@link #POSIX_API} to the no-op provider.
     */
    public static synchronized void useNoOpPosixApi() {
        POSIX_API = new NoOpPosixAPI("Explicitly disabled");
    }

    /**
     * Returns the affinity mask byte length for {@code nprocsConf} CPUs,
     * rounded up to 8-byte words with a minimum of 8 bytes.
     */
    public static int cpuSetSize(int nprocsConf) {
        if (nprocsConf <= 64)
            return 8;
        return (int) (((long) nprocsConf + 63L) / 64L * 8L);
    }
}

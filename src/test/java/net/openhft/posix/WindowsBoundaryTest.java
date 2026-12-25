/*
 * Copyright 2013-2025 chronicle.software; SPDX-License-Identifier: Apache-2.0
 */
package net.openhft.posix;

import static org.junit.Assert.assertEquals;
import static org.junit.Assume.assumeTrue;

import net.openhft.posix.internal.windows.WindowsNative;
import net.openhft.posix.internal.windows.WindowsPosixAPI;

import org.junit.Test;

import java.lang.reflect.Proxy;

public class WindowsBoundaryTest {
    @Test
    public void capNativeCountsWithoutLargeBuffers() {
        assumeTrue(System.getProperty("os.name").startsWith("Windows"));
        int[] count = {0};
        WindowsNative nativeApi =
                (WindowsNative)
                        Proxy.newProxyInstance(
                                WindowsNative.class.getClassLoader(),
                                new Class<?>[] {WindowsNative.class},
                                (proxy, method, args) -> {
                                    if (method.getName().equals("_read")
                                            || method.getName().equals("_write")) {
                                        count[0] = (int) args[2];
                                        return 17;
                                    }
                                    throw new AssertionError(method.getName());
                                });
        PosixAPI api = new WindowsPosixAPI(nativeApi);
        assertEquals(17, api.read(1, 1, Long.MAX_VALUE));
        assertEquals(Integer.MAX_VALUE, count[0]);
        assertEquals(17, api.write(1, 1, 1L << 32));
        assertEquals(Integer.MAX_VALUE, count[0]);
    }
}

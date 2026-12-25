/*
 * Copyright 2013-2025 chronicle.software; SPDX-License-Identifier: Apache-2.0
 */
package net.openhft.posix;

import net.openhft.posix.internal.windows.WindowsNative;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;

/** Creates {@link WindowsNative} test proxies from a method invocation handler. */
final class WindowsNativeProxy {
    private WindowsNativeProxy() {
    }

    static WindowsNative of(InvocationHandler handler) {
        return (WindowsNative) Proxy.newProxyInstance(
                WindowsNative.class.getClassLoader(),
                new Class<?>[] {WindowsNative.class},
                handler);
    }
}

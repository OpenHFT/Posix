/*
 * Copyright 2013-2025 chronicle.software; SPDX-License-Identifier: Apache-2.0
 */
package net.openhft.posix.internal.jnr;

import jnr.constants.platform.OpenFlags;
import net.openhft.posix.OpenFlag;

/**
 * Translates stable facade values at the native Unix ABI boundary
 * while preserving unambiguous native {@link OpenFlags} bit masks.
 */
final class UnixConstants {
    private static final OpenFlag[] OPEN_FLAGS = OpenFlag.values();
    private static final OpenFlags[] NATIVE_OPEN_FLAGS = OpenFlags.values();
    private static final int HIGH_FACADE_MASK =
            OpenFlag.O_ASYNC.value()
                    | OpenFlag.O_FSYNC.value()
                    | OpenFlag.O_CREAT.value()
                    | OpenFlag.O_TRUNC.value()
                    | OpenFlag.O_EXCL.value();

    private UnixConstants() {
    }

    static int whence(int whence, boolean darwin) {
        if (darwin && (whence == 3 || whence == 4))
            return 7 - whence; // Darwin: SEEK_HOLE=3, SEEK_DATA=4.
        return whence;
    }

    static int gettidSyscall(String cpu) {
        switch (cpu) {
            case "aarch64":
                return 178;
            case "arm":
            case "i386":
                return 224;
            case "x86_64":
                return 186;
            default:
                return -1;
        }
    }

    static int openFlags(int flags) {
        if (flags < 0)
            return -1;
        int result = flags & 3;
        if (result == 3)
            return -1;
        int remaining = flags & ~3;
        boolean usedHighFacade = (remaining & HIGH_FACADE_MASK) != 0;
        for (OpenFlag flag : OPEN_FLAGS) {
            int bit = flag.value();
            if (bit <= 2 || (remaining & bit) == 0)
                continue;
            OpenFlags nativeFlag = OpenFlags.valueOf(flag.name());
            if (!nativeFlag.defined())
                return -1;
            result |= nativeFlag.intValue();
            remaining &= ~bit;
        }
        if (remaining == 0)
            return result;
        if (usedHighFacade)
            return -1;

        int matchedNative = 0;
        for (OpenFlags nativeFlag : NATIVE_OPEN_FLAGS) {
            if (!nativeFlag.defined() || nativeFlag == OpenFlags.O_ACCMODE)
                continue;
            int mask = nativeFlag.intValue();
            if (mask > 2 && (remaining & mask) == mask)
                matchedNative |= mask;
        }
        return (remaining & ~matchedNative) == 0 ? (result | matchedNative) : -1;
    }
}

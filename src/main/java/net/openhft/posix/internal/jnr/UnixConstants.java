/*
 * Copyright 2013-2025 chronicle.software; SPDX-License-Identifier: Apache-2.0
 */
package net.openhft.posix.internal.jnr;

import jnr.constants.platform.OpenFlags;
import net.openhft.posix.OpenFlag;

/** Translates stable {@link OpenFlag} facade values at the native Unix ABI boundary. */
final class UnixConstants {
    private static final OpenFlag[] OPEN_FLAGS = OpenFlag.values();

    private UnixConstants() {
    }

    static int openFlags(int flags) {
        int result = flags & 3;
        if (result == 3)
            return -1;
        int remaining = flags & ~3;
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
        return remaining == 0 ? result : -1;
    }
}

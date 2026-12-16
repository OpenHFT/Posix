/*
 * Copyright 2013-2025 chronicle.software; SPDX-License-Identifier: Apache-2.0
 */
package net.openhft.posix;

/**
 * Constants for the {@code lseek(2)} {@code whence} argument.
 *
 * <p>Use {@link #seekValue()} for the integer overload of {@code PosixAPI.lseek}.</p>
 *
 * @see <a href="https://man7.org/linux/man-pages/man2/lseek.2.html">lseek(2)</a>
 */
public enum WhenceFlag {
    /** Offset is set to {@code offset} bytes. */
    SEEK_SET(0),

    /** Add {@code offset} to the current location. */
    SEEK_CUR(1),

    /** Set offset relative to end of file. */
    SEEK_END(2),

    /** Move to the next data region at or after {@code offset}. */
    SEEK_DATA(3),

    /** Move to the next hole at or after {@code offset}. */
    SEEK_HOLE(4);

    private final int seekValue;

    WhenceFlag(int seekValue) {
        this.seekValue = seekValue;
    }

    /**
     * @return the portable whence value accepted by {@link PosixAPI#lseek(int, long, int)}
     */
    public int seekValue() {
        return seekValue;
    }

    /**
     * @return the historical one-based flag value
     * @deprecated Use {@link #seekValue()} or pass this enum directly to {@code lseek}.
     */
    @Deprecated
    public int value() {
        return seekValue + 1;
    }
}

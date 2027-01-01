/*
 * Copyright 2013-2025 chronicle.software; SPDX-License-Identifier: Apache-2.0
 */
package net.openhft.posix;

import net.openhft.posix.internal.PosixAPIHolder;
import net.openhft.posix.internal.noop.NoOpPosixAPI;
import org.junit.Test;
import java.util.BitSet;
import static net.openhft.posix.internal.UnsafeMemory.UNSAFE;
import static org.junit.Assert.*;

public class AffinitySummaryBoundaryTest {
    @Test
    public void cpuSetSizeHandlesMinimumAndOverflowBoundaries() {
        assertEquals(8, PosixAPIHolder.cpuSetSize(Integer.MIN_VALUE));
        assertEquals(8, PosixAPIHolder.cpuSetSize(-1));
        assertEquals(8, PosixAPIHolder.cpuSetSize(0));
        assertEquals(8, PosixAPIHolder.cpuSetSize(1));
        assertEquals(8, PosixAPIHolder.cpuSetSize(64));
        assertEquals(16, PosixAPIHolder.cpuSetSize(65));
        assertEquals(24, PosixAPIHolder.cpuSetSize(129));
        assertEquals(268_435_456, PosixAPIHolder.cpuSetSize(Integer.MAX_VALUE));
    }

    @Test
    public void settersAcrossWordBoundariesAndInvalidBounds() {
        BitSet range = new BitSet();
        for (int cpu = 31; cpu <= 64; cpu++)
            range.set(cpu);
        Backend api = new Backend(129, range, true);
        assertEquals(0, api.sched_setaffinity_as(1, 128));
        assertEquals(0, api.sched_setaffinity_range(2, 31, 64));
        assertEquals("31-64", api.sched_getaffinity_summary(42));
        assertEquals(3, api.frees);
        assertThrows(IllegalArgumentException.class, () -> api.sched_setaffinity_as(1, -1));
        assertThrows(IllegalArgumentException.class, () -> api.sched_setaffinity_as(1, 129));
        assertThrows(IllegalArgumentException.class, () -> api.sched_setaffinity_range(1, 0, 129));
        assertThrows(IllegalArgumentException.class, () -> api.sched_setaffinity_range(1, 5, 4));
        assertThrows(IllegalArgumentException.class, () -> api.sched_setaffinity_range(1, -1, 1));
        assertEquals(3, api.frees);
    }

    @Test
    public void masksAcrossWordBoundariesMatchIndependentRangeOracle() {
        for (int cpus : new int[]{1, 31, 32, 33, 63, 64, 65, 95, 96, 127, 128, 129}) {
            for (int pattern = 0; pattern < 4; pattern++) {
                BitSet mask = new BitSet();
                for (int cpu = 0; cpu < cpus; cpu++)
                    if (pattern == 1 || pattern == 2 && cpu % 3 != 0 || pattern == 3 && cpu == cpus - 1)
                        mask.set(cpu);
                Backend api = new Backend(cpus, mask);
                assertEquals("cpus=" + cpus + ", pattern=" + pattern, ranges(mask), api.sched_getaffinity_summary(42));
                assertEquals(1, api.frees);
            }
        }
    }

    @Test
    public void providerErrorAndExceptionBothReleaseAllocation() {
        Backend error = new Backend(64, new BitSet());
        error.result = -1;
        assertEquals("na: 22", error.sched_getaffinity_summary(42));
        assertEquals(1, error.frees);
        Backend throwing = new Backend(64, new BitSet());
        throwing.failure = new IllegalStateException("provider failed");
        assertSame(throwing.failure, assertThrows(IllegalStateException.class, () -> throwing.sched_getaffinity_summary(42)));
        assertEquals(1, throwing.frees);
    }

    private static String ranges(BitSet mask) {
        StringBuilder result = new StringBuilder();
        for (int start = mask.nextSetBit(0); start >= 0; ) {
            int end = mask.nextClearBit(start);
            if (result.length() != 0) result.append(',');
            result.append(start).append('-').append(end - 1);
            start = mask.nextSetBit(end);
        }
        return result.toString();
    }

    static final class Backend extends NoOpPosixAPI {
        final int cpus;
        final BitSet mask;
        final boolean canaries;
        int frees, result;
        RuntimeException failure;
        Backend(int cpus, BitSet mask) {
            this(cpus, mask, false);
        }
        Backend(int cpus, BitSet mask, boolean canaries) {
            super("test");
            this.cpus = cpus;
            this.mask = mask;
            this.canaries = canaries;
        }
        @Override public int get_nprocs_conf() {
            return cpus;
        }
        @Override public long malloc(long size) {
            if (canaries) {
                long allocation = UNSAFE.allocateMemory(size + 16);
                UNSAFE.setMemory(allocation, size + 16, (byte) 0x5a);
                return allocation + 8;
            }
            long ptr = UNSAFE.allocateMemory(size);
            UNSAFE.setMemory(ptr, size, (byte) 0);
            return ptr;
        }
        @Override public void free(long ptr) {
            frees++;
            if (canaries) {
                int size = PosixAPIHolder.cpuSetSize(cpus);
                assertEquals(0x5a5a5a5a5a5a5a5aL, UNSAFE.getLong(ptr - 8));
                assertEquals(0x5a5a5a5a5a5a5a5aL, UNSAFE.getLong(ptr + size));
                UNSAFE.freeMemory(ptr - 8);
                return;
            }
            UNSAFE.freeMemory(ptr);
        }
        @Override public int lastError() {
            return 22;
        }
        @Override public int sched_setaffinity(int pid, int size, long ptr) {
            assertEquals(PosixAPIHolder.cpuSetSize(cpus), size);
            for (int i = 0; i < cpus; i++) {
                boolean set = (UNSAFE.getByte(ptr + i / 8) & (1 << (i & 7))) != 0;
                assertEquals(pid == 1 ? i == 128 : i >= 31 && i <= 64, set);
            }
            return 0;
        }
        @Override public int sched_getaffinity(int pid, int size, long ptr) {
            assertEquals(42, pid);
            if (failure != null) throw failure;
            if (result != 0 || size < PosixAPIHolder.cpuSetSize(cpus)) return -1;
            if (canaries) UNSAFE.setMemory(ptr, size, (byte) 0);
            byte[] bytes = mask.toByteArray();
            for (int i = 0; i < bytes.length; i++) UNSAFE.putByte(ptr + i, bytes[i]);
            return 0;
        }
    }
}

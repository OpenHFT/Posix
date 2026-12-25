/*
 * Copyright 2013-2025 chronicle.software; SPDX-License-Identifier: Apache-2.0
 */
package net.openhft.posix;

import static net.openhft.posix.internal.UnsafeMemory.UNSAFE;

import static org.junit.Assert.*;
import static org.junit.Assume.assumeTrue;

import net.openhft.posix.internal.windows.WindowsNative;
import net.openhft.posix.internal.windows.WindowsPosixAPI;

import org.junit.Test;

import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

public class WindowsMappingFailureTest {
    @Test
    public void releasesOwnedHandlesOnBothMappingFailurePaths() {
        assumeTrue(System.getProperty("os.name").startsWith("Windows"));
        for (boolean createFails : new boolean[] {true, false}) {
            long errno = UNSAFE.allocateMemory(8);
            Set<Long> closed = new HashSet<>();
            WindowsNative binding =
                    WindowsNativeProxy.of(
                            (proxy, method, args) -> {
                                switch (method.getName()) {
                                    case "_errno":
                                        return errno;
                                    case "_get_osfhandle":
                                        return 100L;
                                    case "GetSystemInfo":
                                        UNSAFE.putInt((long) args[0] + 40, 65536);
                                        return null;
                                    case "GetFileSizeEx":
                                        UNSAFE.putLong((long) args[1], 65536);
                                        return 1;
                                    case "GetCurrentProcess":
                                        return -1L;
                                    case "DuplicateHandle":
                                        UNSAFE.putLong((long) args[3], 200);
                                        return 1;
                                    case "CreateFileMappingW":
                                        return createFails ? 0L : 300L;
                                    case "MapViewOfFile":
                                        return 0L;
                                    case "winError":
                                        return 5;
                                    case "CloseHandle":
                                        assertTrue(closed.add((Long) args[0]));
                                        return 1;
                                    default:
                                        throw new AssertionError(
                                                "Unexpected call " + method.getName());
                                }
                            });
            try {
                PosixAPI api = new WindowsPosixAPI(binding);
                assertEquals(-1, api.mmap(0, 4096, 3, 1, 1, 0));
                assertEquals(13, api.lastError());
                assertTrue(closed.contains(200L));
                assertEquals(!createFails, closed.contains(300L));
                assertFalse(closed.contains(100L));
                assertEquals(-1, api.munmap(123, 4096));
                assertEquals(22, api.lastError());
            } finally {
                UNSAFE.freeMemory(errno);
            }
        }
    }

    @Test
    public void flushDoesNotBlockOtherViewAndBlocksSameViewUnmap() throws Exception {
        assumeTrue(System.getProperty("os.name").startsWith("Windows"));
        long errno = UNSAFE.allocateMemory(8);
        CountDownLatch flushingFirst = new CountDownLatch(1);
        CountDownLatch releaseFirst = new CountDownLatch(1);
        AtomicLong nextView = new AtomicLong(0x100000L);
        AtomicLong nextDup = new AtomicLong(200L);
        AtomicInteger firstCloses = new AtomicInteger();
        AtomicReference<Throwable> failure = new AtomicReference<>();
        WindowsNative binding =
                WindowsNativeProxy.of(
                        (proxy, method, args) -> {
                            switch (method.getName()) {
                                case "_errno":
                                    return errno;
                                case "_get_osfhandle":
                                    return 100L;
                                case "GetSystemInfo":
                                    UNSAFE.putInt((long) args[0] + 40, 65536);
                                    return null;
                                case "GetFileSizeEx":
                                    UNSAFE.putLong((long) args[1], 65536);
                                    return 1;
                                case "GetCurrentProcess":
                                    return -1L;
                                case "DuplicateHandle":
                                    UNSAFE.putLong((long) args[3], nextDup.getAndIncrement());
                                    return 1;
                                case "CreateFileMappingW":
                                    return 300L;
                                case "MapViewOfFile":
                                    return nextView.getAndAdd(0x20000L);
                                case "FlushViewOfFile":
                                    if ((long) args[0] == 0x100000L) {
                                        flushingFirst.countDown();
                                        assertTrue(releaseFirst.await(5, TimeUnit.SECONDS));
                                        assertEquals(0, firstCloses.get());
                                    }
                                    return 1;
                                case "FlushFileBuffers":
                                    return 1;
                                case "UnmapViewOfFile":
                                    return 1;
                                case "CloseHandle":
                                    if ((long) args[0] == 200L) firstCloses.incrementAndGet();
                                    return 1;
                                default:
                                    throw new AssertionError("Unexpected call " + method.getName());
                            }
                        });
        try {
            PosixAPI api = new WindowsPosixAPI(binding);
            long view1 = api.mmap(0, 4096, MMapProt.PROT_READ_WRITE, MMapFlag.SHARED, 1, 0);
            long view2 = api.mmap(0, 4096, MMapProt.PROT_READ_WRITE, MMapFlag.SHARED, 1, 0);
            Thread flusher =
                    new Thread(
                            () -> {
                                try {
                                    assertEquals(0, api.msync(view1, 4096, MSyncFlag.MS_SYNC));
                                } catch (Throwable t) {
                                    failure.compareAndSet(null, t);
                                }
                            },
                            "view1-msync");
            Thread unmapper =
                    new Thread(
                            () -> {
                                try {
                                    assertEquals(0, api.munmap(view1, 4096));
                                } catch (Throwable t) {
                                    failure.compareAndSet(null, t);
                                }
                            },
                            "view1-munmap");
            flusher.start();
            try {
                assertTrue(flushingFirst.await(5, TimeUnit.SECONDS));
                // View 2 operations must proceed while view 1 is blocked in FlushViewOfFile.
                assertEquals(0, api.msync(view2, 4096, MSyncFlag.MS_SYNC));
                assertEquals(0, api.munmap(view2, 4096));
                unmapper.start();
                long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
                while (unmapper.getState() != Thread.State.BLOCKED
                        && unmapper.isAlive()
                        && System.nanoTime() < deadline) Thread.yield();
                assertEquals(Thread.State.BLOCKED, unmapper.getState());
                assertEquals(0, firstCloses.get());
            } finally {
                releaseFirst.countDown();
                flusher.join(5000);
                unmapper.join(5000);
            }
            assertNull(failure.get());
            assertEquals(1, firstCloses.get());
        } finally {
            UNSAFE.freeMemory(errno);
        }
    }
}

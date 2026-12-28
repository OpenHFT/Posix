/*
 * Copyright 2013-2025 chronicle.software; SPDX-License-Identifier: Apache-2.0
 */
package net.openhft.posix.internal.jnr;

import jnr.ffi.LibraryLoader;
import jnr.ffi.annotations.LongLong;
import jnr.ffi.types.uintptr_t;

import net.openhft.posix.internal.windows.WindowsNative;

/** Primitive JNR bindings; descriptors and errno belong to msvcrt. */
public final class WindowsJNRNative implements WindowsNative {
    public interface Crt {
        int _wopen(@uintptr_t long filename, int oflag, int pmode);

        int _close(int fd);

        int _read(int fd, @uintptr_t long buffer, int bufferSize);

        int _write(int fd, @uintptr_t long buffer, int count);

        @LongLong
        long _lseeki64(int fd, @LongLong long offset, int origin);

        int _chsize_s(int fd, @LongLong long size);

        @uintptr_t
        long _errno();

        @uintptr_t
        long strerror(int errnum);

        int _getpid();
    }

    public interface Kernel {
        int GetCurrentThreadId();

        int GetActiveProcessorCount(int groupNumber);

        int GetMaximumProcessorCount(int groupNumber);

        void GetSystemTimeAsFileTime(@uintptr_t long systemTimeAsFileTime);

        @uintptr_t
        long GetCurrentProcess();

        @uintptr_t
        long GetCurrentThread();

        int GetProcessTimes(
                @uintptr_t long process,
                @uintptr_t long creationTime,
                @uintptr_t long exitTime,
                @uintptr_t long kernelTime,
                @uintptr_t long userTime);

        int GetThreadTimes(
                @uintptr_t long thread,
                @uintptr_t long creationTime,
                @uintptr_t long exitTime,
                @uintptr_t long kernelTime,
                @uintptr_t long userTime);
    }

    private final Crt c = LibraryLoader.create(Crt.class).load("msvcrt");
    private final Kernel k = LibraryLoader.create(Kernel.class).load("kernel32");

    @Override
    public int _wopen(long filename, int oflag, int pmode) {
        return c._wopen(filename, oflag, pmode);
    }

    @Override
    public int _close(int fd) {
        return c._close(fd);
    }

    @Override
    public int _read(int fd, long buffer, int bufferSize) {
        return c._read(fd, buffer, bufferSize);
    }

    @Override
    public int _write(int fd, long buffer, int count) {
        return c._write(fd, buffer, count);
    }

    @Override
    public long _lseeki64(int fd, long offset, int origin) {
        return c._lseeki64(fd, offset, origin);
    }

    @Override
    public int _chsize_s(int fd, long size) {
        return c._chsize_s(fd, size);
    }

    @Override
    public long _errno() {
        return c._errno();
    }

    @Override
    public long strerror(int errnum) {
        return c.strerror(errnum);
    }

    @Override
    public int _getpid() {
        return c._getpid();
    }

    @Override
    public int GetCurrentThreadId() {
        return k.GetCurrentThreadId();
    }

    @Override
    public int GetActiveProcessorCount(int groupNumber) {
        return k.GetActiveProcessorCount(groupNumber);
    }

    @Override
    public int GetMaximumProcessorCount(int groupNumber) {
        return k.GetMaximumProcessorCount(groupNumber);
    }

    @Override
    public void GetSystemTimeAsFileTime(long systemTimeAsFileTime) {
        k.GetSystemTimeAsFileTime(systemTimeAsFileTime);
    }

    @Override
    public long GetCurrentProcess() {
        return k.GetCurrentProcess();
    }

    @Override
    public long GetCurrentThread() {
        return k.GetCurrentThread();
    }

    @Override
    public int GetProcessTimes(
            long process, long creationTime, long exitTime, long kernelTime, long userTime) {
        return k.GetProcessTimes(process, creationTime, exitTime, kernelTime, userTime);
    }

    @Override
    public int GetThreadTimes(
            long thread, long creationTime, long exitTime, long kernelTime, long userTime) {
        return k.GetThreadTimes(thread, creationTime, exitTime, kernelTime, userTime);
    }

    @Override
    public int winError() {
        return jnr.ffi.Runtime.getRuntime(k).getLastError();
    }
}

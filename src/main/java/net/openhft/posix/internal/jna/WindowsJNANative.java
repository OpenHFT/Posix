/*
 * Copyright 2013-2025 chronicle.software; SPDX-License-Identifier: Apache-2.0
 */
package net.openhft.posix.internal.jna;

import com.sun.jna.Library;
import com.sun.jna.Native;
import com.sun.jna.Pointer;

import net.openhft.posix.internal.windows.WindowsNative;

/** Windows x64 JNA binding. Pointer wrappers may allocate. */
public final class WindowsJNANative implements WindowsNative {
    public interface Crt extends Library {
        int _wopen(Pointer filename, int oflag, int pmode);

        int _close(int fd);

        int _read(int fd, Pointer buffer, int bufferSize);

        int _write(int fd, Pointer buffer, int count);

        long _lseeki64(int fd, long offset, int origin);

        int _chsize_s(int fd, long size);

        Pointer _errno();

        Pointer strerror(int errnum);

        int _getpid();
    }

    public interface Kernel extends Library {
        int GetCurrentThreadId();

        int GetActiveProcessorCount(int groupNumber);

        int GetMaximumProcessorCount(int groupNumber);

        void GetSystemTimeAsFileTime(Pointer systemTimeAsFileTime);

        Pointer GetCurrentProcess();

        Pointer GetCurrentThread();

        int GetProcessTimes(
                Pointer process,
                Pointer creationTime,
                Pointer exitTime,
                Pointer kernelTime,
                Pointer userTime);

        int GetThreadTimes(
                Pointer thread,
                Pointer creationTime,
                Pointer exitTime,
                Pointer kernelTime,
                Pointer userTime);
    }

    private final Crt c = Native.load("msvcrt", Crt.class);
    private final Kernel k = Native.load("kernel32", Kernel.class);

    @Override
    public int _wopen(long filename, int oflag, int pmode) {
        return c._wopen(new Pointer(filename), oflag, pmode);
    }

    @Override
    public int _close(int fd) {
        return c._close(fd);
    }

    @Override
    public int _read(int fd, long buffer, int bufferSize) {
        return c._read(fd, new Pointer(buffer), bufferSize);
    }

    @Override
    public int _write(int fd, long buffer, int count) {
        return c._write(fd, new Pointer(buffer), count);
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
        return Pointer.nativeValue(c._errno());
    }

    @Override
    public long strerror(int errnum) {
        return Pointer.nativeValue(c.strerror(errnum));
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
        k.GetSystemTimeAsFileTime(new Pointer(systemTimeAsFileTime));
    }

    @Override
    public long GetCurrentProcess() {
        return Pointer.nativeValue(k.GetCurrentProcess());
    }

    @Override
    public long GetCurrentThread() {
        return Pointer.nativeValue(k.GetCurrentThread());
    }

    @Override
    public int GetProcessTimes(
            long process, long creationTime, long exitTime, long kernelTime, long userTime) {
        return k.GetProcessTimes(
                new Pointer(process),
                new Pointer(creationTime),
                new Pointer(exitTime),
                new Pointer(kernelTime),
                new Pointer(userTime));
    }

    @Override
    public int GetThreadTimes(
            long thread, long creationTime, long exitTime, long kernelTime, long userTime) {
        return k.GetThreadTimes(
                new Pointer(thread),
                new Pointer(creationTime),
                new Pointer(exitTime),
                new Pointer(kernelTime),
                new Pointer(userTime));
    }

    @Override
    public int winError() {
        return Native.getLastError();
    }
}

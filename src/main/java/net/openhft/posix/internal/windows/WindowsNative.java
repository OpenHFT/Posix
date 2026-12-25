/*
 * Copyright 2013-2025 chronicle.software; SPDX-License-Identifier: Apache-2.0
 */
package net.openhft.posix.internal.windows;

/** Internal Windows x64 ABI boundary. All pointer arguments are caller-owned. */
public interface WindowsNative {
    //CHECKSTYLE:OFF MethodName
    int _wopen(long filename, int oflag, int pmode);
    int _close(int fd);
    int _read(int fd, long buffer, int bufferSize);
    int _write(int fd, long buffer, int count);
    long _lseeki64(int fd, long offset, int origin);
    int _chsize_s(int fd, long size);
    long _errno();
    long strerror(int errnum);
    int _getpid();
    int GetCurrentThreadId();
    int GetActiveProcessorCount(int groupNumber);
    int GetMaximumProcessorCount(int groupNumber);
    void GetSystemTimeAsFileTime(long systemTimeAsFileTime);
    long GetCurrentProcess();
    long GetCurrentThread();
    int GetProcessTimes(
            long process, long creationTime, long exitTime, long kernelTime, long userTime);
    int GetThreadTimes(
            long thread, long creationTime, long exitTime, long kernelTime, long userTime);
    int winError();
    //CHECKSTYLE:ON MethodName
}

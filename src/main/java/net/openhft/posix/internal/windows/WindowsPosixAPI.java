/*
 * Copyright 2013-2025 chronicle.software; SPDX-License-Identifier: Apache-2.0
 */
package net.openhft.posix.internal.windows;

import static net.openhft.posix.internal.UnsafeMemory.UNSAFE;

import net.openhft.posix.ClockId;
import net.openhft.posix.OpenFlag;
import net.openhft.posix.PosixAPI;

import java.io.IOException;
import java.nio.charset.Charset;

/** Shared Windows x64 contracts. Addresses must reference valid caller-owned memory.
 * Unsupported calls set CRT ENOSYS; the legacy void mlockall remains a no-op. */
public class WindowsPosixAPI implements PosixAPI {
    protected static final int ENOENT = 2, EIO = 5, EBADF = 9, ENOMEM = 12,
            EACCES = 13, EINVAL = 22, ENOSPC = 28, ENOSYS = 40;
    private static final int ACCESS_MODE_MASK =
            OpenFlag.O_WRONLY.value() | OpenFlag.O_RDWR.value();
    private static final int O_APPEND = OpenFlag.O_APPEND.value();
    private static final int O_CREAT = OpenFlag.O_CREAT.value();
    private static final int O_TRUNC = OpenFlag.O_TRUNC.value();
    private static final int O_EXCL = OpenFlag.O_EXCL.value();
    private static final int SUPPORTED_OPEN_FLAGS =
            ACCESS_MODE_MASK | O_APPEND | O_CREAT | O_TRUNC | O_EXCL;
    private static final int CRT_O_CREAT = 0x100;
    private static final int CRT_O_TRUNC = 0x200;
    private static final int CRT_O_EXCL = 0x400;
    private static final int CRT_O_BINARY = 0x8000;
    private static final int POSIX_PERM_READ = 0444;
    private static final int POSIX_PERM_WRITE = 0222;
    private static final int CRT_S_IREAD = 0x100;
    private static final int CRT_S_IWRITE = 0x80;
    private static final int ALL_PROCESSOR_GROUPS = 0xffff;
    private static final long WINDOWS_TO_UNIX_EPOCH_100NS = 116444736000000000L;

    protected final WindowsNative nativeApi;

    public WindowsPosixAPI(WindowsNative nativeApi) {
        if (!System.getProperty("os.name", "").startsWith("Windows") || UNSAFE.addressSize() != 8)
            throw new UnsupportedOperationException(
                    "Windows providers require a 64-bit Windows JVM");
        this.nativeApi = nativeApi;
    }

    protected final int fail(int error) {
        UNSAFE.putInt(nativeApi._errno(), error);
        return -1;
    }

    protected final int winFail() {
        switch (nativeApi.winError()) {
            case 2:
            case 3:
                return fail(ENOENT);
            case 5:
            case 32:
            case 33:
                return fail(EACCES);
            case 6:
                return fail(EBADF);
            case 8:
            case 14:
            case 1453:
                return fail(ENOMEM);
            case 87:
            case 487:
                return fail(EINVAL);
            case 112:
                return fail(ENOSPC);
            case 50:
            case 120:
                return fail(ENOSYS);
            default:
                return fail(EIO);
        }
    }

    protected static long wideString(CharSequence value) {
        long pointer = UNSAFE.allocateMemory(((long) value.length() + 1) * 2);
        for (int i = 0; i < value.length(); i++) UNSAFE.putChar(pointer + 2L * i, value.charAt(i));
        UNSAFE.putChar(pointer + 2L * value.length(), '\0');
        return pointer;
    }

    @Override
    public int open(CharSequence path, int flags, int perm) {
        // Public flags are not CRT flags.
        if ((flags & ACCESS_MODE_MASK) == ACCESS_MODE_MASK
                || (flags & ~SUPPORTED_OPEN_FLAGS) != 0)
            return fail(EINVAL);
        if (path == null || path.toString().indexOf('\0') >= 0) return fail(EINVAL);
        int crtFlags = (flags & ACCESS_MODE_MASK) | (flags & O_APPEND) | CRT_O_BINARY;
        if ((flags & O_CREAT) != 0) crtFlags |= CRT_O_CREAT;
        if ((flags & O_TRUNC) != 0) crtFlags |= CRT_O_TRUNC;
        if ((flags & O_EXCL) != 0) crtFlags |= CRT_O_EXCL;
        int crtPerm = ((perm & POSIX_PERM_READ) != 0 ? CRT_S_IREAD : 0)
                | ((perm & POSIX_PERM_WRITE) != 0 ? CRT_S_IWRITE : 0);
        long name = wideString(path);
        try {
            return nativeApi._wopen(name, crtFlags, crtPerm);
        } finally {
            UNSAFE.freeMemory(name);
        }
    }

    @Override
    public int close(int fd) {
        return nativeApi._close(fd);
    }

    @Override
    public long lseek(int fd, long offset, int whence) {
        if (whence < 0 || whence > 2) return fail(EINVAL);
        return nativeApi._lseeki64(fd, offset, whence);
    }

    @Override
    public int ftruncate(int fd, long length) {
        if (length < 0) return fail(EINVAL);
        int error = nativeApi._chsize_s(fd, length);
        return error == 0 ? 0 : fail(error);
    }

    @Override
    public long read(int fd, long buffer, long length) {
        if (length < 0 || (buffer == 0 && length != 0)) return fail(EINVAL);
        return nativeApi._read(fd, buffer, (int) Math.min(length, Integer.MAX_VALUE));
    }

    @Override
    public long write(int fd, long buffer, long length) {
        if (length < 0 || (buffer == 0 && length != 0)) return fail(EINVAL);
        return nativeApi._write(fd, buffer, (int) Math.min(length, Integer.MAX_VALUE));
    }

    @Override
    public int lastError() {
        return UNSAFE.getInt(nativeApi._errno());
    }

    @Override
    public String strerror(int error) {
        long pointer = nativeApi.strerror(error);
        if (pointer == 0) return "Unknown error " + error;
        int length = 0;
        while (length < 1024 && UNSAFE.getByte(pointer + length) != 0) length++;
        byte[] bytes = new byte[length];
        for (int i = 0; i < length; i++) bytes[i] = UNSAFE.getByte(pointer + i);
        return new String(bytes, Charset.defaultCharset());
    }

    @Override
    public long malloc(long size) {
        return UNSAFE.allocateMemory(size);
    }

    @Override
    public void free(long pointer) {
        UNSAFE.freeMemory(pointer);
    }

    @Override
    public int getpid() {
        return nativeApi._getpid();
    }

    @Override
    public int gettid() {
        return nativeApi.GetCurrentThreadId();
    }

    @Override
    public int get_nprocs() {
        return nativeApi.GetActiveProcessorCount(ALL_PROCESSOR_GROUPS);
    }

    @Override
    public int get_nprocs_conf() {
        return nativeApi.GetMaximumProcessorCount(ALL_PROCESSOR_GROUPS);
    }

    @Override
    public long clock_gettime(int clock) {
        if (clock == ClockId.CLOCK_MONOTONIC.value()) return System.nanoTime();
        if (clock != ClockId.CLOCK_REALTIME.value()
                && clock != ClockId.CLOCK_PROCESS_CPUTIME_ID.value()
                && clock != ClockId.CLOCK_THREAD_CPUTIME_ID.value())
            throw new IllegalArgumentException("Clock not available on Windows: " + clock);
        long times = malloc(32);
        try {
            if (clock == ClockId.CLOCK_REALTIME.value()) {
                nativeApi.GetSystemTimeAsFileTime(times);
                return (UNSAFE.getLong(times) - WINDOWS_TO_UNIX_EPOCH_100NS) * 100;
            }
            int result =
                    clock == ClockId.CLOCK_PROCESS_CPUTIME_ID.value()
                            ? nativeApi.GetProcessTimes(
                                    nativeApi.GetCurrentProcess(),
                                    times,
                                    times + 8,
                                    times + 16,
                                    times + 24)
                            : nativeApi.GetThreadTimes(
                                    nativeApi.GetCurrentThread(),
                                    times,
                                    times + 8,
                                    times + 16,
                                    times + 24);
            if (result == 0) {
                winFail();
                throw new IllegalStateException("Unable to read Windows CPU clock: " + lastError());
            }
            return (UNSAFE.getLong(times + 16) + UNSAFE.getLong(times + 24)) * 100;
        } finally {
            free(times);
        }
    }

    @Override
    public int gettimeofday(long timeval) {
        if (timeval == 0) return fail(EINVAL);
        long nanos = clock_gettime(ClockId.CLOCK_REALTIME.value());
        UNSAFE.putLong(timeval, nanos / 1_000_000_000L);
        UNSAFE.putLong(timeval + 8, (nanos % 1_000_000_000L) / 1000);
        return 0;
    }

    @Override
    public int fallocate(int fd, int mode, long offset, long length) {
        return fail(ENOSYS);
    }

    @Override
    public int lockf(int fd, int cmd, long length) {
        return fail(ENOSYS);
    }

    @Override
    public long mmap(long addr, long length, int prot, int flags, int fd, long offset) {
        return fail(ENOSYS);
    }

    @Override
    public int munmap(long addr, long length) {
        return fail(ENOSYS);
    }

    @Override
    public int msync(long addr, long length, int flags) {
        return fail(ENOSYS);
    }

    @Override
    public int madvise(long addr, long length, int advice) {
        return fail(ENOSYS);
    }

    @Override
    public boolean mlock(long addr, long length) {
        fail(ENOSYS);
        return false;
    }

    @Override
    public boolean mlock2(long addr, long length, boolean onFault) {
        fail(ENOSYS);
        return false;
    }

    @Override
    public void mlockall(int flags) {
        fail(ENOSYS);
    }

    @Override
    public int sched_setaffinity(int pid, int size, long mask) {
        return fail(ENOSYS);
    }

    @Override
    public int sched_getaffinity(int pid, int size, long mask) {
        return fail(ENOSYS);
    }

    @Override
    public long du(String filename) throws IOException {
        throw new IOException("Disk usage not available on Windows");
    }
}

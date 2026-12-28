/*
 * Copyright 2013-2025 chronicle.software; SPDX-License-Identifier: Apache-2.0
 */
package net.openhft.posix.internal.windows;

import static net.openhft.posix.internal.UnsafeMemory.UNSAFE;

import net.openhft.posix.ClockId;
import net.openhft.posix.MAdviseFlag;
import net.openhft.posix.MMapFlag;
import net.openhft.posix.MMapProt;
import net.openhft.posix.MSyncFlag;
import net.openhft.posix.OpenFlag;
import net.openhft.posix.PosixAPI;

import java.io.IOException;
import java.nio.charset.Charset;
import java.util.Map;
import java.util.NavigableMap;
import java.util.TreeMap;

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
    private static final int SYSTEM_INFO_SIZE = 48;
    private static final int SYSTEM_INFO_ALLOCATION_GRANULARITY_OFFSET = 40;
    private static final int WIN32_MEMORY_RANGE_ENTRY_SIZE = 16;
    protected static final int DUPLICATE_SAME_ACCESS = 0x2;
    private static final int PAGE_READONLY = 0x02;
    private static final int PAGE_READWRITE = 0x04;
    private static final int PAGE_WRITECOPY = 0x08;
    private static final int FILE_MAP_COPY = 0x01;
    private static final int FILE_MAP_WRITE = 0x02;
    private static final int FILE_MAP_READ = 0x04;
    private static final int FILE_MAP_READ_WRITE = FILE_MAP_READ | FILE_MAP_WRITE;

    protected final WindowsNative nativeApi;
    private final Object viewsLock = new Object();
    private final NavigableMap<Long, View> views = new TreeMap<>();

    private static final class View {
        final Object lock = new Object();
        final long length, file;
        final boolean writableShared;
        boolean unmapped;

        View(long length, long file, boolean writableShared) {
            this.length = length;
            this.file = file;
            this.writableShared = writableShared;
        }
    }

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
    public synchronized int fallocate(int fd, int mode, long offset, long length) {
        if (mode != 0) return fail(ENOSYS);
        if (offset < 0 || length <= 0 || offset > Long.MAX_VALUE - length) return fail(EINVAL);
        long handle = nativeApi._get_osfhandle(fd);
        if (handle == -1) return -1;
        long info = malloc(24);
        try {
            if (nativeApi.GetFileInformationByHandleEx(handle, 1, info, 24) == 0) return winFail();
            long eof = UNSAFE.getLong(info + 8);
            long allocation = UNSAFE.getLong(info);
            long end = Math.max(eof, offset + length);
            UNSAFE.putLong(info, Math.max(allocation, end));
            if (nativeApi.SetFileInformationByHandle(handle, 5, info, 8) == 0) return winFail();
            return end > eof ? ftruncate(fd, end) : 0;
        } finally {
            free(info);
        }
    }

    @Override
    public int lockf(int fd, int cmd, long length) {
        // F_TEST, to-EOF and backwards ranges have no implemented equivalent.
        if (cmd == 3 || length <= 0) return fail(ENOSYS);
        if (cmd < 0 || cmd > 3) return fail(EINVAL);
        long handle = nativeApi._get_osfhandle(fd);
        if (handle == -1) return -1;
        long offset = lseek(fd, 0, 1);
        if (offset < 0) return -1;
        if (offset > Long.MAX_VALUE - length) return fail(EINVAL);
        long overlapped = malloc(32);
        try {
            UNSAFE.setMemory(overlapped, 32, (byte) 0);
            UNSAFE.putInt(overlapped + 16, (int) offset);
            UNSAFE.putInt(overlapped + 20, (int) (offset >>> 32));
            int result =
                    cmd == 0
                            ? nativeApi.UnlockFileEx(
                                    handle, 0, (int) length, (int) (length >>> 32), overlapped)
                            : nativeApi.LockFileEx(
                                    handle,
                                    cmd == 2 ? 3 : 2,
                                    0,
                                    (int) length,
                                    (int) (length >>> 32),
                                    overlapped);
            return result != 0 ? 0 : winFail();
        } finally {
            free(overlapped);
        }
    }

    @Override
    public long mmap(long addr, long length, int prot, int flags, int fd, long offset) {
        if (addr != 0) return fail(ENOSYS);
        if (length <= 0 || offset < 0 || offset > Long.MAX_VALUE - length) return fail(EINVAL);
        if ((prot != MMapProt.PROT_READ.value() && prot != MMapProt.PROT_READ_WRITE.value())
                || (flags != MMapFlag.SHARED.value() && flags != MMapFlag.PRIVATE.value()))
            return fail(ENOSYS);
        long file = nativeApi._get_osfhandle(fd);
        if (file == -1) return -1;
        long scratch = malloc(SYSTEM_INFO_SIZE), duplicate = 0, mapping = 0, view = 0;
        try {
            nativeApi.GetSystemInfo(scratch);
            long granularity =
                    UNSAFE.getInt(scratch + SYSTEM_INFO_ALLOCATION_GRANULARITY_OFFSET)
                            & 0xffffffffL;
            if (granularity == 0 || offset % granularity != 0) return fail(EINVAL);
            if (nativeApi.GetFileSizeEx(file, scratch) == 0) return winFail();
            if (offset + length > UNSAFE.getLong(scratch)) return fail(EINVAL);
            long process = nativeApi.GetCurrentProcess();
            if (nativeApi.DuplicateHandle(
                            process, file, process, scratch, 0, 0, DUPLICATE_SAME_ACCESS)
                    == 0)
                return winFail();
            duplicate = UNSAFE.getLong(scratch);
            boolean writable = prot == MMapProt.PROT_READ_WRITE.value();
            boolean shared = flags == MMapFlag.SHARED.value();
            int protection = writable ? (shared ? PAGE_READWRITE : PAGE_WRITECOPY) : PAGE_READONLY;
            int access = writable ? (shared ? FILE_MAP_READ_WRITE : FILE_MAP_COPY) : FILE_MAP_READ;
            mapping = nativeApi.CreateFileMappingW(duplicate, 0, protection, 0, 0, 0);
            if (mapping == 0) return winFail();
            view =
                    nativeApi.MapViewOfFile(
                            mapping, access, (int) (offset >>> 32), (int) offset, length);
            if (view == 0) return winFail();
            synchronized (viewsLock) {
                views.put(view, new View(length, duplicate, writable && shared));
            }
            long result = view;
            duplicate = 0;
            view = 0;
            return result;
        } finally {
            if (view != 0) nativeApi.UnmapViewOfFile(view);
            if (mapping != 0) nativeApi.CloseHandle(mapping);
            if (duplicate != 0) nativeApi.CloseHandle(duplicate);
            free(scratch);
        }
    }

    @Override
    public int munmap(long addr, long length) {
        final View view;
        synchronized (viewsLock) {
            view = views.get(addr);
        }
        if (view == null || view.length != length) return fail(EINVAL);
        // Lock hierarchy: view.lock -> viewsLock (viewsLock never acquires view.lock).
        synchronized (view.lock) {
            if (view.unmapped) return fail(EINVAL);
            if (nativeApi.UnmapViewOfFile(addr) == 0) return winFail();
            view.unmapped = true;
            synchronized (viewsLock) {
                views.remove(addr, view);
            }
            return nativeApi.CloseHandle(view.file) != 0 ? 0 : winFail();
        }
    }

    @Override
    public int msync(long addr, long length, int flags) {
        if (flags != MSyncFlag.MS_SYNC.value()) return fail(ENOSYS);
        if (length <= 0 || addr <= 0 || addr > Long.MAX_VALUE - length) return fail(EINVAL);
        final View view;
        synchronized (viewsLock) {
            Map.Entry<Long, View> entry = views.floorEntry(addr);
            if (entry == null) return fail(EINVAL);
            long start = entry.getKey();
            View candidate = entry.getValue();
            if (addr - start > candidate.length || length > candidate.length - (addr - start))
                return fail(EINVAL);
            view = candidate;
        }
        synchronized (view.lock) {
            if (view.unmapped) return fail(EINVAL);
            if (nativeApi.FlushViewOfFile(addr, length) == 0) return winFail();
            if (view.writableShared && nativeApi.FlushFileBuffers(view.file) == 0)
                return winFail();
            return 0;
        }
    }

    @Override
    public int flushMappedView(long addr, long length) {
        if (addr <= 0 || length <= 0 || addr > Long.MAX_VALUE - length) return fail(EINVAL);
        return nativeApi.FlushViewOfFile(addr, length) != 0 ? 0 : winFail();
    }

    @Override
    public FileSync retainFileSync(java.io.FileDescriptor descriptor) throws IOException {
        if (descriptor == null) throw new IOException("Missing file descriptor");
        final long handle;
        try {
            long offset =
                    UNSAFE.objectFieldOffset(
                            java.io.FileDescriptor.class.getDeclaredField("handle"));
            handle = UNSAFE.getLong(descriptor, offset);
        } catch (ReflectiveOperationException e) {
            throw new IOException("Cannot obtain Windows file handle", e);
        }
        if (!descriptor.valid() || handle == -1 || handle == 0)
            throw new IOException("Closed Windows file descriptor");
        RetainedFileSync result = new RetainedFileSync(0);
        long scratch = malloc(8);
        try {
            long process = nativeApi.GetCurrentProcess();
            if (nativeApi.DuplicateHandle(
                            process, handle, process, scratch, 0, 0, DUPLICATE_SAME_ACCESS)
                    == 0) {
                winFail();
                throw new IOException("DuplicateHandle failed: " + lastError());
            }
            result.handle = UNSAFE.getLong(scratch);
            return result;
        } finally {
            free(scratch);
        }
    }

    private final class RetainedFileSync implements FileSync {
        private long handle;

        RetainedFileSync(long handle) {
            this.handle = handle;
        }

        @Override
        public synchronized void force() throws IOException {
            if (handle == 0) throw new IOException("Retained file handle closed");
            if (nativeApi.FlushFileBuffers(handle) == 0) {
                winFail();
                throw new IOException("FlushFileBuffers failed: " + lastError());
            }
        }

        @Override
        public synchronized void close() throws IOException {
            if (handle == 0) return;
            long releasing = handle;
            handle = 0;
            if (nativeApi.CloseHandle(releasing) == 0) {
                winFail();
                throw new IOException("CloseHandle failed: " + lastError());
            }
        }
    }

    @Override
    public boolean prefetchMappedView(long addr, long length) {
        if (addr <= 0 || length <= 0 || addr > Long.MAX_VALUE - length) {
            fail(EINVAL);
            return false;
        }
        return madvise(addr, length, MAdviseFlag.MADV_WILLNEED.value()) == 0;
    }

    @Override
    public int madvise(long addr, long length, int advice) {
        if (advice != MAdviseFlag.MADV_WILLNEED.value()) return fail(ENOSYS);
        if (addr == 0 || length <= 0) return fail(EINVAL);
        long range = malloc(WIN32_MEMORY_RANGE_ENTRY_SIZE);
        try {
            UNSAFE.putLong(range, addr);
            UNSAFE.putLong(range + 8, length);
            try {
                return nativeApi.PrefetchVirtualMemory(nativeApi.GetCurrentProcess(), 1, range, 0)
                                != 0
                        ? 0
                        : winFail();
            } catch (UnsatisfiedLinkError unsupported) {
                return fail(ENOSYS);
            }
        } finally {
            free(range);
        }
    }

    @Override
    public boolean mlock(long addr, long length) {
        if (addr == 0 || length <= 0) {
            fail(EINVAL);
            return false;
        }
        if (nativeApi.VirtualLock(addr, length) != 0) return true;
        winFail();
        return false;
    }

    @Override
    public boolean mlock2(long addr, long length, boolean onFault) {
        if (!onFault) return mlock(addr, length);
        fail(ENOSYS);
        return false;
    }

    @Override
    public void mlockall(int flags) {
        fail(ENOSYS);
    }

    private long threadHandle(int tid, boolean write) {
        return tid == 0
                ? nativeApi.GetCurrentThread()
                : nativeApi.OpenThread(write ? 0x60 : 0x40, 0, tid);
    }

    @Override
    public int sched_setaffinity(int pid, int size, long mask) {
        if (get_nprocs_conf() > 64) return fail(ENOSYS);
        if (size < 8 || mask == 0) return fail(EINVAL);
        long bits = UNSAFE.getLong(mask);
        int count = get_nprocs_conf();
        if (bits == 0 || (count < 64 && (bits >>> count) != 0)) return fail(EINVAL);
        for (int i = 8; i < size; i++) if (UNSAFE.getByte(mask + i) != 0) return fail(EINVAL);
        long handle = threadHandle(pid, true);
        if (handle == 0) return winFail();
        long affinity = 0;
        try {
            affinity = malloc(32);
            UNSAFE.setMemory(affinity, 32, (byte) 0);
            if (nativeApi.GetThreadGroupAffinity(handle, affinity + 16) == 0) return winFail();
            if (UNSAFE.getShort(affinity + 24) != 0) return fail(ENOSYS);
            UNSAFE.putLong(affinity, bits);
            return nativeApi.SetThreadGroupAffinity(handle, affinity, affinity + 16) != 0
                    ? 0
                    : winFail();
        } finally {
            if (affinity != 0) free(affinity);
            if (pid != 0) nativeApi.CloseHandle(handle);
        }
    }

    @Override
    public int sched_getaffinity(int pid, int size, long mask) {
        if (get_nprocs_conf() > 64) return fail(ENOSYS);
        if (size < 8 || mask == 0) return fail(EINVAL);
        long handle = threadHandle(pid, false);
        if (handle == 0) return winFail();
        long affinity = 0;
        try {
            affinity = malloc(16);
            if (nativeApi.GetThreadGroupAffinity(handle, affinity) == 0) return winFail();
            if (UNSAFE.getShort(affinity + 8) != 0) return fail(ENOSYS);
            UNSAFE.setMemory(mask, size, (byte) 0);
            UNSAFE.putLong(mask, UNSAFE.getLong(affinity));
            return 0;
        } finally {
            if (affinity != 0) free(affinity);
            if (pid != 0) nativeApi.CloseHandle(handle);
        }
    }

    @Override
    public long du(String filename) throws IOException {
        int fd = open(filename, 0, 0);
        if (fd < 0) throw new IOException("Unable to open file for disk usage: " + lastErrorStr());
        long info = 0;
        try {
            info = malloc(24);
            long handle = nativeApi._get_osfhandle(fd);
            if (nativeApi.GetFileInformationByHandleEx(handle, 1, info, 24) == 0) {
                winFail();
                throw new IOException("Unable to read disk usage: " + lastErrorStr());
            }
            long allocated = UNSAFE.getLong(info);
            // Preserve the existing facade's du convention: allocated KiB.
            return allocated / 1024 + (allocated % 1024 == 0 ? 0 : 1);
        } finally {
            if (info != 0) free(info);
            close(fd);
        }
    }
}

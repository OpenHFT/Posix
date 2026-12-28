/*
 * Copyright 2013-2025 chronicle.software; SPDX-License-Identifier: Apache-2.0
 */
package net.openhft.posix.internal.jnr;

import jnr.ffi.LibraryLoader;
import jnr.ffi.annotations.LongLong;
import jnr.ffi.types.size_t;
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

        @uintptr_t
        long _get_osfhandle(int fd);
    }

    public interface Kernel {
        int GetFileInformationByHandleEx(
                @uintptr_t long handle, int type, @uintptr_t long info, int length);

        int SetFileInformationByHandle(
                @uintptr_t long handle, int fileInfoClass, @uintptr_t long fileInfo, int bufferSize);

        int GetCompressedFileSizeW(@uintptr_t long filename, @uintptr_t long fileSizeHigh);

        int LockFileEx(
                @uintptr_t long file,
                int flags,
                int reserved,
                int numberOfBytesToLockLow,
                int numberOfBytesToLockHigh,
                @uintptr_t long overlapped);

        int UnlockFileEx(
                @uintptr_t long file,
                int reserved,
                int numberOfBytesToUnlockLow,
                int numberOfBytesToUnlockHigh,
                @uintptr_t long overlapped);

        @uintptr_t
        long OpenThread(int desiredAccess, int inheritHandle, int threadId);

        int GetThreadGroupAffinity(@uintptr_t long thread, @uintptr_t long groupAffinity);

        int SetThreadGroupAffinity(
                @uintptr_t long thread,
                @uintptr_t long groupAffinity,
                @uintptr_t long previousGroupAffinity);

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

        @uintptr_t
        long CreateFileMappingW(
                @uintptr_t long file,
                @uintptr_t long fileMappingAttributes,
                int protect,
                int maximumSizeHigh,
                int maximumSizeLow,
                @uintptr_t long name);

        @uintptr_t
        long MapViewOfFile(
                @uintptr_t long fileMappingObject,
                int desiredAccess,
                int fileOffsetHigh,
                int fileOffsetLow,
                @size_t long numberOfBytesToMap);

        int UnmapViewOfFile(@uintptr_t long baseAddress);

        int CloseHandle(@uintptr_t long object);

        int FlushViewOfFile(@uintptr_t long baseAddress, @size_t long numberOfBytesToFlush);

        int FlushFileBuffers(@uintptr_t long file);

        int DuplicateHandle(
                @uintptr_t long sourceProcessHandle,
                @uintptr_t long sourceHandle,
                @uintptr_t long targetProcessHandle,
                @uintptr_t long targetHandle,
                int desiredAccess,
                int inheritHandle,
                int options);

        int GetFileSizeEx(@uintptr_t long file, @uintptr_t long fileSize);

        void GetSystemInfo(@uintptr_t long systemInfo);

        int VirtualLock(@uintptr_t long address, @size_t long size);

        int PrefetchVirtualMemory(
                @uintptr_t long process,
                @size_t long numberOfEntries,
                @uintptr_t long virtualAddresses,
                int flags);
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
    public long _get_osfhandle(int fd) {
        return c._get_osfhandle(fd);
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
    public long CreateFileMappingW(
            long file,
            long fileMappingAttributes,
            int protect,
            int maximumSizeHigh,
            int maximumSizeLow,
            long name) {
        return k.CreateFileMappingW(
                file, fileMappingAttributes, protect, maximumSizeHigh, maximumSizeLow, name);
    }

    @Override
    public long MapViewOfFile(
            long fileMappingObject,
            int desiredAccess,
            int fileOffsetHigh,
            int fileOffsetLow,
            long numberOfBytesToMap) {
        return k.MapViewOfFile(
                fileMappingObject, desiredAccess, fileOffsetHigh, fileOffsetLow, numberOfBytesToMap);
    }

    @Override
    public int UnmapViewOfFile(long baseAddress) {
        return k.UnmapViewOfFile(baseAddress);
    }

    @Override
    public int CloseHandle(long object) {
        return k.CloseHandle(object);
    }

    @Override
    public int FlushViewOfFile(long baseAddress, long numberOfBytesToFlush) {
        return k.FlushViewOfFile(baseAddress, numberOfBytesToFlush);
    }

    @Override
    public int FlushFileBuffers(long file) {
        return k.FlushFileBuffers(file);
    }

    @Override
    public int DuplicateHandle(
            long sourceProcessHandle,
            long sourceHandle,
            long targetProcessHandle,
            long targetHandle,
            int desiredAccess,
            int inheritHandle,
            int options) {
        return k.DuplicateHandle(
                sourceProcessHandle,
                sourceHandle,
                targetProcessHandle,
                targetHandle,
                desiredAccess,
                inheritHandle,
                options);
    }

    @Override
    public int GetFileSizeEx(long file, long fileSize) {
        return k.GetFileSizeEx(file, fileSize);
    }

    @Override
    public void GetSystemInfo(long systemInfo) {
        k.GetSystemInfo(systemInfo);
    }

    @Override
    public int VirtualLock(long address, long size) {
        return k.VirtualLock(address, size);
    }

    @Override
    public int PrefetchVirtualMemory(
            long process, long numberOfEntries, long virtualAddresses, int flags) {
        return k.PrefetchVirtualMemory(process, numberOfEntries, virtualAddresses, flags);
    }

    @Override
    public int winError() {
        return jnr.ffi.Runtime.getRuntime(k).getLastError();
    }

    @Override
    public int GetFileInformationByHandleEx(long handle, int type, long info, int length) {
        return k.GetFileInformationByHandleEx(handle, type, info, length);
    }

    @Override
    public int SetFileInformationByHandle(long handle, int fileInfoClass, long fileInfo, int bufferSize) {
        return k.SetFileInformationByHandle(handle, fileInfoClass, fileInfo, bufferSize);
    }

    @Override
    public int GetCompressedFileSizeW(long filename, long fileSizeHigh) {
        return k.GetCompressedFileSizeW(filename, fileSizeHigh);
    }

    @Override
    public int LockFileEx(
            long file,
            int flags,
            int reserved,
            int numberOfBytesToLockLow,
            int numberOfBytesToLockHigh,
            long overlapped) {
        return k.LockFileEx(
                file, flags, reserved, numberOfBytesToLockLow, numberOfBytesToLockHigh, overlapped);
    }

    @Override
    public int UnlockFileEx(
            long file,
            int reserved,
            int numberOfBytesToUnlockLow,
            int numberOfBytesToUnlockHigh,
            long overlapped) {
        return k.UnlockFileEx(file, reserved, numberOfBytesToUnlockLow, numberOfBytesToUnlockHigh, overlapped);
    }

    @Override
    public long OpenThread(int desiredAccess, int inheritHandle, int threadId) {
        return k.OpenThread(desiredAccess, inheritHandle, threadId);
    }

    @Override
    public int GetThreadGroupAffinity(long thread, long groupAffinity) {
        return k.GetThreadGroupAffinity(thread, groupAffinity);
    }

    @Override
    public int SetThreadGroupAffinity(long thread, long groupAffinity, long previousGroupAffinity) {
        return k.SetThreadGroupAffinity(thread, groupAffinity, previousGroupAffinity);
    }
}

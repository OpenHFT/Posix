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

        Pointer _get_osfhandle(int fd);
    }

    public interface Kernel extends Library {
        int GetFileInformationByHandleEx(Pointer handle, int type, Pointer info, int length);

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

        Pointer CreateFileMappingW(
                Pointer file,
                Pointer fileMappingAttributes,
                int protect,
                int maximumSizeHigh,
                int maximumSizeLow,
                Pointer name);

        Pointer MapViewOfFile(
                Pointer fileMappingObject,
                int desiredAccess,
                int fileOffsetHigh,
                int fileOffsetLow,
                long numberOfBytesToMap);

        int UnmapViewOfFile(Pointer baseAddress);

        int CloseHandle(Pointer object);

        int FlushViewOfFile(Pointer baseAddress, long numberOfBytesToFlush);

        int FlushFileBuffers(Pointer file);

        int DuplicateHandle(
                Pointer sourceProcessHandle,
                Pointer sourceHandle,
                Pointer targetProcessHandle,
                Pointer targetHandle,
                int desiredAccess,
                int inheritHandle,
                int options);

        int GetFileSizeEx(Pointer file, Pointer fileSize);

        void GetSystemInfo(Pointer systemInfo);

        int VirtualLock(Pointer address, long size);

        int PrefetchVirtualMemory(
                Pointer process, long numberOfEntries, Pointer virtualAddresses, int flags);

        int SetFileInformationByHandle(Pointer handle, int fileInfoClass, Pointer fileInfo, int bufferSize);

        int GetCompressedFileSizeW(Pointer filename, Pointer fileSizeHigh);

        int LockFileEx(
                Pointer file,
                int flags,
                int reserved,
                int numberOfBytesToLockLow,
                int numberOfBytesToLockHigh,
                Pointer overlapped);

        int UnlockFileEx(
                Pointer file,
                int reserved,
                int numberOfBytesToUnlockLow,
                int numberOfBytesToUnlockHigh,
                Pointer overlapped);

        Pointer OpenThread(int desiredAccess, int inheritHandle, int threadId);

        int GetThreadGroupAffinity(Pointer thread, Pointer groupAffinity);

        int SetThreadGroupAffinity(Pointer thread, Pointer groupAffinity, Pointer previousGroupAffinity);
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
    public long _get_osfhandle(int fd) {
        return Pointer.nativeValue(c._get_osfhandle(fd));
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
    public long CreateFileMappingW(
            long file,
            long fileMappingAttributes,
            int protect,
            int maximumSizeHigh,
            int maximumSizeLow,
            long name) {
        return Pointer.nativeValue(
                k.CreateFileMappingW(
                        new Pointer(file),
                        new Pointer(fileMappingAttributes),
                        protect,
                        maximumSizeHigh,
                        maximumSizeLow,
                        new Pointer(name)));
    }

    @Override
    public long MapViewOfFile(
            long fileMappingObject,
            int desiredAccess,
            int fileOffsetHigh,
            int fileOffsetLow,
            long numberOfBytesToMap) {
        return Pointer.nativeValue(
                k.MapViewOfFile(
                        new Pointer(fileMappingObject),
                        desiredAccess,
                        fileOffsetHigh,
                        fileOffsetLow,
                        numberOfBytesToMap));
    }

    @Override
    public int UnmapViewOfFile(long baseAddress) {
        return k.UnmapViewOfFile(new Pointer(baseAddress));
    }

    @Override
    public int CloseHandle(long object) {
        return k.CloseHandle(new Pointer(object));
    }

    @Override
    public int FlushViewOfFile(long baseAddress, long numberOfBytesToFlush) {
        return k.FlushViewOfFile(new Pointer(baseAddress), numberOfBytesToFlush);
    }

    @Override
    public int FlushFileBuffers(long file) {
        return k.FlushFileBuffers(new Pointer(file));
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
                new Pointer(sourceProcessHandle),
                new Pointer(sourceHandle),
                new Pointer(targetProcessHandle),
                new Pointer(targetHandle),
                desiredAccess,
                inheritHandle,
                options);
    }

    @Override
    public int GetFileSizeEx(long file, long fileSize) {
        return k.GetFileSizeEx(new Pointer(file), new Pointer(fileSize));
    }

    @Override
    public void GetSystemInfo(long systemInfo) {
        k.GetSystemInfo(new Pointer(systemInfo));
    }

    @Override
    public int VirtualLock(long address, long size) {
        return k.VirtualLock(new Pointer(address), size);
    }

    @Override
    public int PrefetchVirtualMemory(
            long process, long numberOfEntries, long virtualAddresses, int flags) {
        return k.PrefetchVirtualMemory(
                new Pointer(process), numberOfEntries, new Pointer(virtualAddresses), flags);
    }

    @Override
    public int winError() {
        return Native.getLastError();
    }

    @Override
    public int GetFileInformationByHandleEx(long handle, int type, long info, int length) {
        return k.GetFileInformationByHandleEx(new Pointer(handle), type, new Pointer(info), length);
    }

    @Override
    public int SetFileInformationByHandle(long handle, int fileInfoClass, long fileInfo, int bufferSize) {
        return k.SetFileInformationByHandle(
                new Pointer(handle), fileInfoClass, new Pointer(fileInfo), bufferSize);
    }

    @Override
    public int GetCompressedFileSizeW(long filename, long fileSizeHigh) {
        return k.GetCompressedFileSizeW(new Pointer(filename), new Pointer(fileSizeHigh));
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
                new Pointer(file),
                flags,
                reserved,
                numberOfBytesToLockLow,
                numberOfBytesToLockHigh,
                new Pointer(overlapped));
    }

    @Override
    public int UnlockFileEx(
            long file,
            int reserved,
            int numberOfBytesToUnlockLow,
            int numberOfBytesToUnlockHigh,
            long overlapped) {
        return k.UnlockFileEx(
                new Pointer(file),
                reserved,
                numberOfBytesToUnlockLow,
                numberOfBytesToUnlockHigh,
                new Pointer(overlapped));
    }

    @Override
    public long OpenThread(int desiredAccess, int inheritHandle, int threadId) {
        return Pointer.nativeValue(k.OpenThread(desiredAccess, inheritHandle, threadId));
    }

    @Override
    public int GetThreadGroupAffinity(long thread, long groupAffinity) {
        return k.GetThreadGroupAffinity(new Pointer(thread), new Pointer(groupAffinity));
    }

    @Override
    public int SetThreadGroupAffinity(long thread, long groupAffinity, long previousGroupAffinity) {
        return k.SetThreadGroupAffinity(
                new Pointer(thread), new Pointer(groupAffinity), new Pointer(previousGroupAffinity));
    }
}

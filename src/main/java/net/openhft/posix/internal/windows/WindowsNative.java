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
    long _get_osfhandle(int fd);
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
    long CreateFileMappingW(
            long file,
            long fileMappingAttributes,
            int protect,
            int maximumSizeHigh,
            int maximumSizeLow,
            long name);
    long MapViewOfFile(
            long fileMappingObject,
            int desiredAccess,
            int fileOffsetHigh,
            int fileOffsetLow,
            long numberOfBytesToMap);
    int UnmapViewOfFile(long baseAddress);
    int CloseHandle(long object);
    int FlushViewOfFile(long baseAddress, long numberOfBytesToFlush);
    int FlushFileBuffers(long file);
    int DuplicateHandle(
            long sourceProcessHandle,
            long sourceHandle,
            long targetProcessHandle,
            long targetHandle,
            int desiredAccess,
            int inheritHandle,
            int options);
    int GetFileSizeEx(long file, long fileSize);
    void GetSystemInfo(long systemInfo);
    int VirtualLock(long address, long size);
    int PrefetchVirtualMemory(
            long process, long numberOfEntries, long virtualAddresses, int flags);
    int SetFileInformationByHandle(long handle, int fileInfoClass, long fileInfo, int bufferSize);
    int GetCompressedFileSizeW(long filename, long fileSizeHigh);
    int LockFileEx(
            long file,
            int flags,
            int reserved,
            int numberOfBytesToLockLow,
            int numberOfBytesToLockHigh,
            long overlapped);
    int UnlockFileEx(
            long file,
            int reserved,
            int numberOfBytesToUnlockLow,
            int numberOfBytesToUnlockHigh,
            long overlapped);
    long OpenThread(int desiredAccess, int inheritHandle, int threadId);
    int GetThreadGroupAffinity(long thread, long groupAffinity);
    int SetThreadGroupAffinity(long thread, long groupAffinity, long previousGroupAffinity);
    int winError();
    int GetFileInformationByHandleEx(long handle, int type, long info, int length);
    //CHECKSTYLE:ON MethodName
}

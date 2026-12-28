/*
 * Copyright 2013-2025 chronicle.software; SPDX-License-Identifier: Apache-2.0
 */
package net.openhft.posix;

import org.junit.Test;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import static net.openhft.posix.internal.UnsafeMemory.UNSAFE;
import static org.junit.Assert.*;

public class RealPosixHighOffsetAndMaskChallengeTest {

    @Test
    public void freshSparseFileHandlesAbove4GiBMmapFdCloseMsyncAndSeek() throws Exception {
        exerciseHighOffsetSparseFile(false);
    }

    @Test
    public void preExistingFileExtendedAbove4GiBPreservesPrefixAndSyncsAfterFdClose() throws Exception {
        exerciseHighOffsetSparseFile(true);
    }

    private static void exerciseHighOffsetSparseFile(boolean preExisting) throws Exception {
        PosixAPI posix = PosixAPI.posix();
        Path dir = Files.createTempDirectory("posix-4gib");
        Path file = dir.resolve(preExisting ? "pre-existing-high.dat" : "fresh-sparse-high.dat");
        long highOffset = (1L << 32) + 65536L; // 4 GiB + 64 KiB
        int pageSize = 4096;
        try {
            if (preExisting) {
                try (FileChannel ch = FileChannel.open(file, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE)) {
                    ByteBuffer hdr = ByteBuffer.allocate(8);
                    hdr.putLong(0, 0x55AA55AA_12345678L);
                    assertEquals(8, ch.write(hdr, 0));
                }
            }
            int flags = preExisting
                    ? OpenFlag.O_RDWR.value()
                    : (OpenFlag.O_CREAT.value() | OpenFlag.O_RDWR.value());
            int fd = posix.open(file.toString(), flags, 0600);
            assertTrue("open failed: " + posix.lastErrorStr(), fd >= 0);
            assertEquals(0, posix.ftruncate(fd, highOffset + pageSize));

            long buf = posix.malloc(16);
            try {
                assertEquals(65536L, posix.lseek(fd, 65536L, WhenceFlag.SEEK_SET));
                UNSAFE.putLong(buf, 0x1122334455667788L);
                assertEquals(8L, posix.write(fd, buf, 8));
                assertEquals(highOffset, posix.lseek(fd, highOffset, WhenceFlag.SEEK_SET));
            } finally {
                posix.free(buf);
            }

            long addr = posix.mmap(0, pageSize, MMapProt.PROT_READ_WRITE, MMapFlag.SHARED, fd, highOffset);
            assertTrue("mmap >4GiB failed: " + addr, addr != -1L && addr != 0L);
            assertEquals(0, posix.close(fd));

            try {
                UNSAFE.putLong(addr, 0xCAFEBABE_DEADBEEFL);
                UNSAFE.putLong(addr + pageSize - 8, 0x01020304_05060708L);
                assertEquals(0, posix.msync(addr, pageSize, MSyncFlag.MS_SYNC));
            } finally {
                assertEquals(0, posix.munmap(addr, pageSize));
            }

            int rfd = posix.open(file.toString(), OpenFlag.O_RDONLY, 0);
            assertTrue(rfd >= 0);
            long rbuf = posix.malloc(16);
            try {
                assertEquals(highOffset + pageSize, posix.lseek(rfd, 0, WhenceFlag.SEEK_END));
                assertEquals(highOffset, posix.lseek(rfd, 1L << 31, WhenceFlag.SEEK_DATA));
                if (preExisting) {
                    try (FileChannel ch = FileChannel.open(file, StandardOpenOption.READ)) {
                        ByteBuffer hdr = ByteBuffer.allocate(8);
                        assertEquals(8, ch.read(hdr, 0));
                        assertEquals(0x55AA55AA_12345678L, hdr.getLong(0));
                    }
                }
                assertEquals(65536L, posix.lseek(rfd, 65536L, WhenceFlag.SEEK_SET));
                assertEquals(8L, posix.read(rfd, rbuf, 8));
                assertEquals(0x1122334455667788L, UNSAFE.getLong(rbuf));

                assertEquals(highOffset, posix.lseek(rfd, highOffset, WhenceFlag.SEEK_SET));
                assertEquals(8L, posix.read(rfd, rbuf, 8));
                assertEquals(0xCAFEBABE_DEADBEEFL, UNSAFE.getLong(rbuf));

                assertEquals(highOffset + pageSize - 8, posix.lseek(rfd, highOffset + pageSize - 8, WhenceFlag.SEEK_SET));
                assertEquals(8L, posix.read(rfd, rbuf, 8));
                assertEquals(0x01020304_05060708L, UNSAFE.getLong(rbuf));
            } finally {
                posix.free(rbuf);
                posix.close(rfd);
            }
        } finally {
            Files.deleteIfExists(file);
            Files.deleteIfExists(dir);
        }
    }
}

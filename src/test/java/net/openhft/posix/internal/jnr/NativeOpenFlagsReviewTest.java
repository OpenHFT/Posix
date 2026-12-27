/*
 * Copyright 2013-2025 chronicle.software; SPDX-License-Identifier: Apache-2.0
 */
package net.openhft.posix.internal.jnr;

import jnr.constants.platform.OpenFlags;
import jnr.ffi.Platform;
import net.openhft.posix.PosixAPI;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.nio.file.Files;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;

public class NativeOpenFlagsReviewTest {
    @Rule
    public TemporaryFolder temp = new TemporaryFolder();

    @Test
    public void linuxNativeAppendMustNeverTruncate() throws Exception {
        assumeTrue(Platform.getNativePlatform().getOS() == Platform.OS.LINUX);
        PosixAPI api = new JNRPosixAPI();
        File file = temp.newFile();
        byte[] contents = {11, 22, 33, 44};
        Files.write(file.toPath(), contents);
        int flags = OpenFlags.O_WRONLY.intValue() | OpenFlags.O_APPEND.intValue();
        assertEquals(0x401, flags);
        int fd = api.open(file.toString(), flags, 0600);
        assertTrue(api.lastErrorStr(), fd >= 0);
        assertEquals(0, api.close(fd));
        assertArrayEquals(contents, Files.readAllBytes(file.toPath()));
    }

    @Test
    public void linuxNativeCreateWithoutTruncPreservesExistingContents() throws Exception {
        assumeTrue(Platform.getNativePlatform().getOS() == Platform.OS.LINUX);
        PosixAPI api = new JNRPosixAPI();
        File file = temp.newFile();
        byte[] contents = {11, 22, 33, 44};
        Files.write(file.toPath(), contents);
        int flags = OpenFlags.O_WRONLY.intValue() | OpenFlags.O_CREAT.intValue();
        int fd = api.open(file.toString(), flags, 0600);
        assertTrue(api.lastErrorStr(), fd >= 0);
        assertEquals(0, api.close(fd));
        assertArrayEquals(contents, Files.readAllBytes(file.toPath()));
    }
}

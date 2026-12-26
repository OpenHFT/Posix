/*
 * Copyright 2013-2025 chronicle.software; SPDX-License-Identifier: Apache-2.0
 */
package net.openhft.posix.internal.jnr;

import jnr.constants.platform.Errno;
import jnr.ffi.Platform;
import net.openhft.posix.PosixAPI;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.io.IOException;

import static org.junit.Assert.assertEquals;
import static org.junit.Assume.assumeTrue;

public class UnixContractTest {
    @Rule
    public TemporaryFolder temporary = new TemporaryFolder();
    private PosixAPI api;

    @Before
    public void unixProvider() {
        assumeTrue(Platform.getNativePlatform().isUnix());
        api = new JNRPosixAPI();
    }

    @Test
    public void mappingFailureReturnsStatusAndErrno() {
        assertEquals(-1, api.mmap(0, 4096, 1, 1, -1, 0));
        assertEquals(Errno.EBADF.intValue(), api.lastError());
    }

    @Test
    public void invalidAffinityReturnsStatusAndErrno() {
        assumeTrue(Platform.getNativePlatform().getOS() == Platform.OS.LINUX);
        assertEquals(-1, api.sched_getaffinity(0, 0, 0));
        assertEquals(Errno.EINVAL.intValue(), api.lastError());
        assertEquals(-1, api.sched_setaffinity(0, 0, 0));
        assertEquals(Errno.EINVAL.intValue(), api.lastError());
    }

    @Test(expected = IOException.class)
    public void diskUsageMissingFileIsAnIoFailure() throws Exception {
        api.du(new File(temporary.getRoot(), "missing file").toString());
    }
}

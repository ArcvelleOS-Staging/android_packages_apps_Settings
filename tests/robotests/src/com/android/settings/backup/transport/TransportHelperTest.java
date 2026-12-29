/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.backup.transport;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import android.app.backup.IBackupManager;

import org.junit.Test;

public class TransportHelperTest {
    private static final String GOOGLE = "com.google.android.gms/.backup.BackupTransportService";
    private static final String LOCAL = "com.android.localtransport/.LocalTransport";
    private static final String D2D = "com.google.android.gms/.backup.migrate.service.D2dTransport";

    private final IBackupManager mService = mock(IBackupManager.class);
    private final TransportHelper mHelper =
            new TransportHelper(mService, new String[] {LOCAL, D2D});

    @Test
    public void noCloudTransport_doesNotWrite() throws Exception {
        when(mService.listAllTransports()).thenReturn(new String[] {LOCAL, D2D});
        assertTrue(mHelper.getTransports().isEmpty());
        assertFalse(mHelper.selectTransport(GOOGLE));
        verify(mService, never()).selectBackupTransport(anyString());
    }

    @Test
    public void googleAfterOta_noSelectionChange() throws Exception {
        when(mService.listAllTransports()).thenReturn(new String[] {GOOGLE, GOOGLE, D2D});
        when(mService.getCurrentTransport()).thenReturn(GOOGLE);
        assertTrue(mHelper.getTransports().size() == 1);
        assertTrue(mHelper.selectTransport(GOOGLE));
        verify(mService, never()).selectBackupTransport(anyString());
    }

    @Test
    public void removedBetweenDisplayAndTap_rejected() throws Exception {
        when(mService.listAllTransports()).thenReturn(new String[] {GOOGLE}, new String[0]);
        assertFalse(mHelper.getTransports().isEmpty());
        assertFalse(mHelper.selectTransport(GOOGLE));
        verify(mService, never()).selectBackupTransport(anyString());
    }

    @Test
    public void explicitChoice_confirmedByManager() throws Exception {
        when(mService.listAllTransports()).thenReturn(new String[] {GOOGLE});
        when(mService.getCurrentTransport()).thenReturn(null, GOOGLE);
        assertTrue(mHelper.selectTransport(GOOGLE));
        verify(mService).selectBackupTransport(GOOGLE);
    }
}

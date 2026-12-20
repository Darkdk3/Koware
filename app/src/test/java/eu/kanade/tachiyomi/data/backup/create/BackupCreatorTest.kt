package eu.kanade.tachiyomi.data.backup.create

import eu.kanade.tachiyomi.BuildConfig
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class BackupCreatorTest {

    @Test
    fun `auto backup filename discovery includes legacy Nightly package`() {
        assertTrue(BackupCreator.isAutoBackupFilename("app.Koware.nightly_2025-01-02_03-04.tachibk"))
        assertTrue(BackupCreator.isAutoBackupFilename("${BuildConfig.APPLICATION_ID}_2025-01-02_03-04.tachibk"))
        assertFalse(BackupCreator.isAutoBackupFilename("app.Koware.nightly_2025-01-02_03-04Xtachibk"))
        assertFalse(BackupCreator.isAutoBackupFilename("app.Koware.other_2025-01-02_03-04.tachibk"))
    }
}

package org.telegram.messenger

import android.content.SharedPreferences
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class CacheByChatsControllerSettingsTest {

    private lateinit var preferences: SharedPreferences
    private lateinit var savedKeepMediaValues: Map<String, Int?>
    private val keepMediaKeys = (0..3).map { keepMediaKey(it) }

    @Before
    fun setUp() {
        preferences = SharedConfig.getPreferences()
        savedKeepMediaValues = keepMediaKeys.associateWith { key ->
            if (preferences.contains(key)) preferences.getInt(key, 0) else null
        }
        val editor = preferences.edit()
        for (key in keepMediaKeys) {
            editor.remove(key)
        }
        editor.commit()
    }

    @After
    fun tearDown() {
        val editor = preferences.edit()
        for ((key, value) in savedKeepMediaValues) {
            if (value == null) {
                editor.remove(key)
            } else {
                editor.putInt(key, value)
            }
        }
        editor.commit()
    }

    @Test
    fun warmedControllersReadChangesMadeByEitherAccount() {
        val account0 = CacheByChatsController(0)
        val account1 = CacheByChatsController(1)

        assertEquals(
            CacheByChatsController.getDefault(CacheByChatsController.KEEP_MEDIA_TYPE_GROUP),
            account0.getKeepMedia(CacheByChatsController.KEEP_MEDIA_TYPE_GROUP)
        )
        assertEquals(
            CacheByChatsController.getDefault(CacheByChatsController.KEEP_MEDIA_TYPE_GROUP),
            account1.getKeepMedia(CacheByChatsController.KEEP_MEDIA_TYPE_GROUP)
        )

        account0.setKeepMedia(CacheByChatsController.KEEP_MEDIA_TYPE_GROUP, CacheByChatsController.KEEP_MEDIA_ONE_WEEK)
        assertSharedGroupValue(CacheByChatsController.KEEP_MEDIA_ONE_WEEK)
        assertEquals(
            CacheByChatsController.KEEP_MEDIA_ONE_WEEK,
            account1.getKeepMedia(CacheByChatsController.KEEP_MEDIA_TYPE_GROUP)
        )

        account1.setKeepMedia(CacheByChatsController.KEEP_MEDIA_TYPE_GROUP, CacheByChatsController.KEEP_MEDIA_ONE_DAY)
        assertSharedGroupValue(CacheByChatsController.KEEP_MEDIA_ONE_DAY)
        assertEquals(
            CacheByChatsController.KEEP_MEDIA_ONE_DAY,
            account0.getKeepMedia(CacheByChatsController.KEEP_MEDIA_TYPE_GROUP)
        )
    }

    @Test
    fun controllerReadsAChangeMadeBeforeItsFirstRead() {
        val writer = CacheByChatsController(0)
        val reader = CacheByChatsController(1)

        writer.setKeepMedia(CacheByChatsController.KEEP_MEDIA_TYPE_GROUP, CacheByChatsController.KEEP_MEDIA_ONE_WEEK)

        assertEquals(
            CacheByChatsController.KEEP_MEDIA_ONE_WEEK,
            reader.getKeepMedia(CacheByChatsController.KEEP_MEDIA_TYPE_GROUP)
        )
    }

    @Test
    fun recreatedControllerReadsThePersistedChange() {
        CacheByChatsController(0).setKeepMedia(CacheByChatsController.KEEP_MEDIA_TYPE_GROUP, CacheByChatsController.KEEP_MEDIA_ONE_WEEK)

        assertEquals(
            CacheByChatsController.KEEP_MEDIA_ONE_WEEK,
            CacheByChatsController(1).getKeepMedia(CacheByChatsController.KEEP_MEDIA_TYPE_GROUP)
        )
    }

    @Test
    fun preexistingPreferenceValuesRemainReadable() {
        preferences.edit()
            .putInt(groupKeepMediaKey(), CacheByChatsController.KEEP_MEDIA_ONE_WEEK)
            .commit()

        assertEquals(
            CacheByChatsController.KEEP_MEDIA_ONE_WEEK,
            CacheByChatsController(1).getKeepMedia(CacheByChatsController.KEEP_MEDIA_TYPE_GROUP)
        )
    }

    @Test
    fun missingValuesKeepTheExistingPerTypeDefaults() {
        val controller = CacheByChatsController(0)

        assertEquals(
            CacheByChatsController.KEEP_MEDIA_FOREVER,
            controller.getKeepMedia(CacheByChatsController.KEEP_MEDIA_TYPE_USER)
        )
        assertEquals(
            CacheByChatsController.KEEP_MEDIA_ONE_MONTH,
            controller.getKeepMedia(CacheByChatsController.KEEP_MEDIA_TYPE_GROUP)
        )
        assertEquals(
            CacheByChatsController.KEEP_MEDIA_ONE_WEEK,
            controller.getKeepMedia(CacheByChatsController.KEEP_MEDIA_TYPE_CHANNEL)
        )
        assertEquals(
            CacheByChatsController.KEEP_MEDIA_TWO_DAY,
            controller.getKeepMedia(CacheByChatsController.KEEP_MEDIA_TYPE_STORIES)
        )
    }

    @Test
    fun unsetSentinelKeepsUsingTheLegacySharedKeepMediaValue() {
        preferences.edit().putInt(groupKeepMediaKey(), -1).commit()

        assertEquals(
            SharedConfig.keepMedia,
            CacheByChatsController(0).getKeepMedia(CacheByChatsController.KEEP_MEDIA_TYPE_GROUP)
        )
    }

    private fun assertSharedGroupValue(expected: Int) {
        assertEquals(expected, preferences.getInt(groupKeepMediaKey(), CacheByChatsController.getDefault(CacheByChatsController.KEEP_MEDIA_TYPE_GROUP)))
    }

    private fun groupKeepMediaKey() = keepMediaKey(CacheByChatsController.KEEP_MEDIA_TYPE_GROUP)

    private fun keepMediaKey(type: Int) = "keep_media_type_$type"
}

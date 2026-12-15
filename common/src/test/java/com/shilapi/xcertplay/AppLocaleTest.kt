package com.shilapi.xcertplay

import android.app.LocaleManager
import android.content.Context
import android.os.LocaleList
import android.view.View
import com.shilapi.xcertplay.host.R
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], manifest = Config.NONE)
class AppLocaleTest {
    private val context get() = RuntimeEnvironment.getApplication()
    private val manager get() = context.getSystemService(LocaleManager::class.java)

    @Test @Config(sdk = [28, 32, 33])
    fun unsetLanguageDefaultsToSimplifiedChineseWithoutOverwritingAStoredChoice() {
        val prefs = context.getSharedPreferences("diplay", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
        assertEquals(AppLocale.SIMPLIFIED_CHINESE, AppLocale.preference(context))
        assertFalse(prefs.contains("app_language"))
    }

    @Test @Config(sdk = [28, 32, 33])
    fun explicitLegacySystemChoiceIsPreserved() {
        context.getSharedPreferences("diplay", Context.MODE_PRIVATE).edit()
            .putString("app_language", AppLocale.SYSTEM).commit()
        assertEquals(AppLocale.SYSTEM, AppLocale.preference(context))
        assertSame(context, AppLocale.wrap(context))
    }

    @Test fun completedPlatformMigrationPreservesEmptySystemChoice() {
        context.getSharedPreferences("diplay", Context.MODE_PRIVATE).edit()
            .putBoolean("app_language_platform_migrated", true).commit()
        manager.applicationLocales = LocaleList.getEmptyLocaleList()
        assertEquals(AppLocale.SYSTEM, AppLocale.preference(context))
        assertTrue(manager.applicationLocales.isEmpty)
    }

    @Test fun pickerOffersOnlyTwoTranslationsAndSystem() {
        assertEquals(listOf("zh", "en", "system"), AppLocale.ALL)
        assertEquals("简体中文", AppLocale.displayName(context, AppLocale.SIMPLIFIED_CHINESE))
        assertEquals("English", AppLocale.displayName(context, AppLocale.ENGLISH))
    }

    @Test fun removedPlatformLocalesFallBackEvenAfterMigration() {
        for (tag in listOf("it", "ar", "zh-Hant", "zh-TW", "ko", "ja")) {
            manager.applicationLocales = LocaleList.forLanguageTags(tag)
            assertEquals(tag, AppLocale.SIMPLIFIED_CHINESE, AppLocale.preference(context))
            assertEquals(tag, "zh-CN", manager.applicationLocales.toLanguageTags())
        }
    }

    @Test @Config(sdk = [28, 32, 33])
    fun removedStoredLanguageFallsBackToSimplifiedChinese() {
        context.getSharedPreferences("diplay", Context.MODE_PRIVATE).edit()
            .putString("app_language", "zh-TW").commit()
        assertEquals(AppLocale.SIMPLIFIED_CHINESE, AppLocale.preference(context))
    }

    @Test fun existingPlatformChineseIsPreservedEvenAfterEarlierDefaultMigration() {
        context.getSharedPreferences("diplay", Context.MODE_PRIVATE).edit()
            .putBoolean("app_language_platform_migrated", true).commit()
        // A previous automatic default cannot be distinguished from an explicit choice.
        manager.applicationLocales = LocaleList.forLanguageTags("zh-CN")
        repeat(2) {
            AppLocale.wrap(context)
            assertEquals("zh-CN", manager.applicationLocales.toLanguageTags())
            assertEquals(AppLocale.SIMPLIFIED_CHINESE, AppLocale.preference(context))
        }
    }

    @Test fun legacySimplifiedChineseChoiceStillMigrates() {
        context.getSharedPreferences("diplay", Context.MODE_PRIVATE).edit()
            .putString("app_language", AppLocale.SIMPLIFIED_CHINESE).commit()
        AppLocale.wrap(context)
        assertEquals("zh-CN", manager.applicationLocales.toLanguageTags())
        assertEquals(AppLocale.SIMPLIFIED_CHINESE, AppLocale.preference(context))
    }

    @Test fun pickerAndSystemSettingsShareTheSamePreference() {
        AppLocale.save(context, AppLocale.ENGLISH)
        assertEquals("en", manager.applicationLocales.toLanguageTags())
        manager.applicationLocales = LocaleList.forLanguageTags("zh-CN")
        assertEquals(AppLocale.SIMPLIFIED_CHINESE, AppLocale.preference(context))
        assertSame(context, AppLocale.wrap(context))
        AppLocale.save(context, AppLocale.SYSTEM)
        assertTrue(manager.applicationLocales.isEmpty)
        assertEquals(AppLocale.SYSTEM, AppLocale.preference(context))
    }

    @Test fun savedEnglishMigratesOnceAndRespectsLaterSystemChanges() {
        context.getSharedPreferences("diplay", Context.MODE_PRIVATE).edit()
            .putString("app_language", "en").commit()
        AppLocale.wrap(context)
        assertEquals("en", manager.applicationLocales.toLanguageTags())
        manager.applicationLocales = LocaleList.getEmptyLocaleList()
        assertEquals(AppLocale.SYSTEM, AppLocale.preference(context))
    }

    @Test fun existingPlatformEnglishWinsOverLegacyPreference() {
        manager.applicationLocales = LocaleList.forLanguageTags("en-US")
        assertEquals(AppLocale.ENGLISH, AppLocale.preference(context))
        assertEquals("en-US", manager.applicationLocales.toLanguageTags())
    }

    @Test @Config(sdk = [28, 32])
    fun olderAndroidWrapsBothLanguagesWithoutChangingGlobalResources() {
        val original = context.resources.configuration.locales.toLanguageTags()
        for ((language, title) in listOf(AppLocale.SIMPLIFIED_CHINESE to "应用语言", AppLocale.ENGLISH to "App language")) {
            AppLocale.save(context, language)
            val wrapped = AppLocale.wrap(context)
            assertEquals(language, wrapped.resources.configuration.locales[0].language)
            assertEquals(title, wrapped.getString(R.string.language_app_language))
            assertEquals(View.LAYOUT_DIRECTION_LTR, wrapped.resources.configuration.layoutDirection)
            assertEquals(original, context.resources.configuration.locales.toLanguageTags())
        }
        AppLocale.save(context, AppLocale.SYSTEM)
        assertSame(context, AppLocale.wrap(context))
    }
}

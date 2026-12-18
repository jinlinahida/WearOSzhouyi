package com.boompala.settings

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class SettingsRepositoryTest {
    private lateinit var dataStoreFile: File
    private lateinit var dataStoreScope: CoroutineScope

    @Before
    fun setUp() {
        dataStoreFile = File.createTempFile("boompala-settings-", ".preferences_pb").apply {
            delete()
        }
        dataStoreScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }

    @After
    fun tearDown() {
        dataStoreScope.cancel()
        dataStoreFile.delete()
    }

    @Test
    fun `defaults and user selections are read from preferences datastore`() = runBlocking {
        val dataStore = PreferenceDataStoreFactory.create(
            scope = dataStoreScope,
            produceFile = { dataStoreFile },
        )
        val repository = SettingsRepository(dataStore)

        assertEquals(AppSettings.DEFAULT, repository.settings.first())

        repository.setScreenMode(ScreenMode.ROUND)
        repository.setContentSize(ContentSize.LARGE)
        repository.setAnimationsEnabled(false)
        repository.setRotaryScrollingEnabled(false)
        repository.setHapticFeedbackEnabled(false)
        repository.setHapticIntensity(HapticIntensity.STRONG)
        repository.setLanguage(AppLanguage.ENGLISH)
        repository.setScalingListEnabled(false)

        val updated = SettingsRepository(dataStore).settings.first()
        assertEquals(ScreenMode.ROUND, updated.screenMode)
        assertEquals(ContentSize.LARGE, updated.contentSize)
        assertEquals(false, updated.animationsEnabled)
        assertEquals(false, updated.rotaryScrollingEnabled)
        assertEquals(false, updated.hapticFeedbackEnabled)
        assertEquals(HapticIntensity.STRONG, updated.hapticIntensity)
        assertEquals(AppLanguage.ENGLISH, updated.language)
        assertEquals(false, updated.scalingListEnabled)
    }

    @Test
    fun `home feature toggles and reordering work in repository`() = runBlocking {
        val dataStore = PreferenceDataStoreFactory.create(
            scope = dataStoreScope,
            produceFile = { dataStoreFile },
        )
        val repository = SettingsRepository(dataStore)

        repository.toggleHomeFeatureVisibility(HomeFeature.SIX_YAO)
        var current = repository.settings.first()
        assertTrue(current.hiddenHomeFeatures.contains(HomeFeature.SIX_YAO))

        repository.toggleHomeFeatureVisibility(HomeFeature.SIX_YAO)
        current = repository.settings.first()
        assertFalse(current.hiddenHomeFeatures.contains(HomeFeature.SIX_YAO))

        val firstFeature = current.effectiveHomeOrder().first()
        val secondFeature = current.effectiveHomeOrder()[1]
        repository.moveHomeFeature(secondFeature, moveUp = true)

        current = repository.settings.first()
        assertEquals(secondFeature, current.effectiveHomeOrder().first())
        assertEquals(firstFeature, current.effectiveHomeOrder()[1])

        val reorderedList = listOf(HomeFeature.MUYU, HomeFeature.COMPASS, HomeFeature.DAILY_FORTUNE)
        repository.setHomeOrder(reorderedList)
        current = repository.settings.first()
        assertEquals(HomeFeature.MUYU, current.homeOrder[0])
        assertEquals(HomeFeature.COMPASS, current.homeOrder[1])
        assertEquals(HomeFeature.DAILY_FORTUNE, current.homeOrder[2])
    }

    @Test
    fun `onboarding status is false by default and can be marked as completed`() = runBlocking {
        val dataStore = PreferenceDataStoreFactory.create(
            scope = dataStoreScope,
            produceFile = { dataStoreFile },
        )
        val repository = SettingsRepository(dataStore)

        assertEquals(false, repository.settings.first().hasCompletedOnboarding)

        repository.setOnboardingCompleted(true)
        assertEquals(true, repository.settings.first().hasCompletedOnboarding)

        val newRepoInstance = SettingsRepository(dataStore)
        assertEquals(true, newRepoInstance.settings.first().hasCompletedOnboarding)
    }

    @Test
    fun `user birth settings can be saved and cleared`() = runBlocking {
        val dataStore = PreferenceDataStoreFactory.create(
            scope = dataStoreScope,
            produceFile = { dataStoreFile },
        )
        val repository = SettingsRepository(dataStore)

        val initial = repository.settings.first()
        assertEquals(null, initial.userBirthDate)
        assertEquals(null, initial.userBirthHour)
        assertEquals(com.boompala.engine.bazi.BaziGender.MALE, initial.userGender)

        repository.setUserBirth(
            birthDate = "1995-10-24",
            birthHour = 9,
            gender = com.boompala.engine.bazi.BaziGender.FEMALE,
        )
        val saved = repository.settings.first()
        assertEquals("1995-10-24", saved.userBirthDate)
        assertEquals(9, saved.userBirthHour)
        assertEquals(com.boompala.engine.bazi.BaziGender.FEMALE, saved.userGender)

        repository.clearUserBirth()
        val cleared = repository.settings.first()
        assertEquals(null, cleared.userBirthDate)
        assertEquals(null, cleared.userBirthHour)
        assertEquals(com.boompala.engine.bazi.BaziGender.MALE, cleared.userGender)
    }

    @Test
    fun `new preferences and resetAllPreferences work as expected`() = runBlocking {
        val dataStore = PreferenceDataStoreFactory.create(
            scope = dataStoreScope,
            produceFile = { dataStoreFile },
        )
        val repository = SettingsRepository(dataStore)

        val initial = repository.settings.first()
        assertFalse(initial.keepScreenOnEnabled)
        assertFalse(initial.compassTrueNorthEnabled)
        assertEquals(0f, initial.compassDeclination)
        assertTrue(initial.tarotReversedEnabled)
        assertFalse(initial.tarotMajorArcanaOnly)

        repository.setKeepScreenOnEnabled(true)
        repository.setCompassTrueNorthEnabled(true)
        repository.setCompassDeclination(-6.0f)
        repository.setTarotReversedEnabled(false)
        repository.setTarotMajorArcanaOnly(true)
        repository.setScreenMode(ScreenMode.ROUND)
        repository.setUserBirth("1990-01-01", 12, com.boompala.engine.bazi.BaziGender.FEMALE)

        var updated = repository.settings.first()
        assertTrue(updated.keepScreenOnEnabled)
        assertTrue(updated.compassTrueNorthEnabled)
        assertEquals(-6.0f, updated.compassDeclination)
        assertFalse(updated.tarotReversedEnabled)
        assertTrue(updated.tarotMajorArcanaOnly)
        assertEquals(ScreenMode.ROUND, updated.screenMode)
        assertEquals("1990-01-01", updated.userBirthDate)

        repository.resetAllPreferences()
        val reset = repository.settings.first()
        assertFalse(reset.keepScreenOnEnabled)
        assertFalse(reset.compassTrueNorthEnabled)
        assertEquals(0f, reset.compassDeclination)
        assertTrue(reset.tarotReversedEnabled)
        assertFalse(reset.tarotMajorArcanaOnly)
        assertEquals(ScreenMode.AUTO, reset.screenMode)
        // Birth profile should be preserved
        assertEquals("1990-01-01", reset.userBirthDate)
        assertEquals(12, reset.userBirthHour)
        assertEquals(com.boompala.engine.bazi.BaziGender.FEMALE, reset.userGender)
    }

    @Test
    fun `muyu count increments and resets correctly`() = runBlocking {
        val dataStore = PreferenceDataStoreFactory.create(
            scope = dataStoreScope,
            produceFile = { dataStoreFile },
        )
        val repository = SettingsRepository(dataStore)

        assertEquals(0L, repository.settings.first().muyuTotalCount)

        repository.incrementMuyuCount(1L)
        assertEquals(1L, repository.settings.first().muyuTotalCount)

        repository.incrementMuyuCount(5L)
        assertEquals(6L, repository.settings.first().muyuTotalCount)

        repository.resetMuyuCount()
        assertEquals(0L, repository.settings.first().muyuTotalCount)
    }

    @Test
    fun `ai settings persist and mutate correctly in repository`() = runBlocking {
        val dataStore = PreferenceDataStoreFactory.create(
            scope = dataStoreScope,
            produceFile = { dataStoreFile },
        )
        val repository = SettingsRepository(dataStore)

        val initial = repository.settings.first()
        assertEquals(AiNetworkMode.LOCAL, initial.aiNetworkMode)
        assertEquals(AiProvider.DEEPSEEK, initial.aiProvider)
        assertEquals("", initial.aiApiKey)

        repository.setAiNetworkMode(AiNetworkMode.ONLINE)
        repository.setAiProvider(AiProvider.OPENAI)
        repository.setAiConfig(
            provider = AiProvider.OPENAI,
            apiKey = "sk-test-key-123456",
        )

        val updated = repository.settings.first()
        assertEquals(AiNetworkMode.ONLINE, updated.aiNetworkMode)
        assertEquals(AiProvider.OPENAI, updated.aiProvider)
        assertEquals("sk-test-key-123456", updated.aiApiKey)
        assertEquals(AiProvider.OPENAI.defaultBaseUrl, updated.effectiveAiBaseUrl)
        assertEquals(AiProvider.OPENAI.defaultModel, updated.effectiveAiModel)

        repository.clearAiApiKey()
        val cleared = repository.settings.first()
        assertEquals("", cleared.aiApiKey)
        assertEquals(AiNetworkMode.ONLINE, cleared.aiNetworkMode)
    }

    @Test
    fun `switching providers only resolves the selected credential`() = runBlocking {
        val store = PreferenceDataStoreFactory.create(scope = dataStoreScope, produceFile = { dataStoreFile })
        val repository = SettingsRepository(store)

        repository.setAiConfig(AiProvider.DEEPSEEK, "fixture-deepseek")
        repository.setAiProvider(AiProvider.OPENAI)
        assertFalse(repository.settings.first().isAiConfigured)
        assertEquals("", repository.settings.first().maskedApiKey())

        repository.setAiConfig(AiProvider.OPENAI, "fixture-openai")
        repository.setAiProvider(AiProvider.DEEPSEEK)
        assertEquals("fixture-deepseek", repository.settings.first().aiApiKey)
        repository.setAiProvider(AiProvider.OPENAI)
        assertEquals("fixture-openai", repository.settings.first().aiApiKey)
        repository.clearAiApiKey()
        assertFalse(repository.settings.first().isAiConfigured)
        repository.setAiProvider(AiProvider.DEEPSEEK)
        assertEquals("fixture-deepseek", repository.settings.first().aiApiKey)
    }

    @Test
    fun `custom credentials stay with the configured request endpoint and survive switching providers`() = runBlocking {
        val store = PreferenceDataStoreFactory.create(scope = dataStoreScope, produceFile = { dataStoreFile })
        val repository = SettingsRepository(store)
        val customUrl = stringPreferencesKey("ai_custom_base_url")

        repository.setAiConfig(AiProvider.CUSTOM, "fixture-a", "https://a.example.test/v1/", "model-a")
        repository.setAiConfig(AiProvider.OPENAI, "fixture-openai", "https://ignored.example.test", "ignored")
        repository.setAiProvider(AiProvider.CUSTOM)
        val restored = repository.settings.first()
        assertEquals("fixture-a", restored.aiApiKey)
        assertEquals("https://a.example.test/v1/", restored.effectiveAiBaseUrl)
        assertEquals("model-a", restored.effectiveAiModel)

        store.edit { it[customUrl] = "https://a.example.test/v1/chat/completions" }
        assertEquals("fixture-a", repository.settings.first().aiApiKey)
        store.edit { it[customUrl] = "https://a.example.test/other/v1" }
        assertFalse(repository.settings.first().isAiConfigured)
        store.edit { it[customUrl] = "https://b.example.test/v1" }
        assertFalse(repository.settings.first().isAiConfigured)
        repository.setAiConfig(AiProvider.CUSTOM, "fixture-b", "https://b.example.test/v1", "model-b")
        assertEquals("fixture-b", repository.settings.first().aiApiKey)
        store.edit { it[customUrl] = "https://a.example.test/v1" }
        assertEquals("fixture-a", repository.settings.first().aiApiKey)
    }

    @Test
    fun `legacy unbound key is never read as configured and reset clears every scoped key`() = runBlocking {
        val store = PreferenceDataStoreFactory.create(scope = dataStoreScope, produceFile = { dataStoreFile })
        val repository = SettingsRepository(store)
        val legacy = stringPreferencesKey("ai_api_key")
        store.edit {
            it[legacy] = "fixture-legacy"
            it[stringPreferencesKey("ai_provider")] = AiProvider.OPENAI.id
        }
        assertFalse(repository.settings.first().isAiConfigured)
        repository.setAiProvider(AiProvider.DEEPSEEK)
        assertEquals(null, store.data.first()[legacy])
        assertFalse(repository.settings.first().isAiConfigured)

        repository.setAiConfig(AiProvider.DEEPSEEK, "fixture-deepseek")
        repository.setAiConfig(AiProvider.CUSTOM, "fixture-custom", "https://custom.example.test/v1", "model")
        repository.resetAllPreferences()
        assertTrue(store.data.first().asMap().keys.none { it.name.startsWith("ai_scoped_key_v1_") })
        assertFalse(repository.settings.first().isAiConfigured)
    }

    @Test
    fun `unreadable scoped ciphertext survives ordinary settings edits`() = runBlocking {
        val store = PreferenceDataStoreFactory.create(scope = dataStoreScope, produceFile = { dataStoreFile })
        val repository = SettingsRepository(store)
        repository.setAiConfig(AiProvider.DEEPSEEK, "fixture-deepseek")
        val encryptedKey = stringPreferencesKey(store.data.first().asMap().keys.single {
            it.name.startsWith("ai_scoped_key_v1_")
        }.name)
        // A test-only envelope that cannot be decrypted in this test.
        val unreadable = "enc:v1:AAAA:AAAA"
        store.edit { it[encryptedKey] = unreadable }

        assertTrue(repository.settings.first().isAiCredentialUnavailable)
        assertFalse(repository.settings.first().isAiConfigured)
        repository.setContentSize(ContentSize.LARGE)
        repository.setAiNetworkMode(AiNetworkMode.ONLINE)
        repository.setAiProvider(AiProvider.OPENAI)
        repository.setAiProvider(AiProvider.DEEPSEEK)
        assertEquals(unreadable, store.data.first()[encryptedKey])
        assertTrue(repository.settings.first().isAiCredentialUnavailable)

        repository.clearAiApiKey()
        assertEquals(null, store.data.first()[encryptedKey])
        assertFalse(repository.settings.first().isAiCredentialUnavailable)
    }
}

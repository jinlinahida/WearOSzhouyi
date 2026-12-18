package com.boompala.settings

import com.boompala.engine.bazi.BaziEngine
import com.boompala.engine.bazi.BaziGender
import com.boompala.engine.bazi.BaziProfile
import java.time.LocalDate

enum class ScreenMode(
    val displayName: String,
) {
    AUTO("自动检测"),
    ROUND("圆屏"),
    SQUARE("方屏"),
}

enum class ContentSize(
    val displayName: String,
    val fontScale: Float,
) {
    SMALL("小", 0.90f),
    STANDARD("标准", 1.0f),
    LARGE("大", 1.10f),
}

enum class HapticIntensity(
    val displayName: String,
) {
    LIGHT("弱"),
    STANDARD("标准"),
    STRONG("强劲"),
}

enum class AppLanguage(
    val code: String,
    val displayName: String,
    val englishName: String,
) {
    CHINESE("zh", "简体中文", "Simplified Chinese"),
    ENGLISH("en", "English", "English"),
}

enum class AiNetworkMode(
    val displayName: String,
) {
    LOCAL("本地纯净"),
    ONLINE("联网 SI"),
}

enum class AiProvider(
    val id: String,
    val displayName: String,
    val defaultBaseUrl: String,
    val defaultModel: String,
) {
    DEEPSEEK("deepseek", "DeepSeek", "https://api.deepseek.com/v1", "deepseek-chat"),
    OPENAI("openai", "OpenAI", "https://api.openai.com/v1", "gpt-4o-mini"),
    MOONSHOT("moonshot", "Moonshot", "https://api.moonshot.cn/v1", "moonshot-v1-8k"),
    CUSTOM("custom", "自定义", "", "");

    companion object {
        fun fromId(id: String): AiProvider =
            entries.find { it.id.equals(id, ignoreCase = true) || it.name.equals(id, ignoreCase = true) } ?: DEEPSEEK
    }
}

enum class HomeFeature(
    val id: String,
    val defaultTitleZh: String,
    val defaultTitleEn: String,
) {
    SIX_YAO("six_yao", "六爻排盘", "Six Yao"),
    MEI_HUA("mei_hua", "时间起卦", "Mei Hua Time"),
    DESTINY_CHART("destiny_chart", "命盘计算", "Destiny Charts"),
    TAROT_ONE("tarot_one", "单牌塔罗", "Tarot Single Card"),
    TAROT_THREE("tarot_three", "时间流三牌", "Tarot Time Flow"),
    TAROT_HOLY_TRIANGLE("tarot_holy_triangle", "圣三角牌阵", "Holy Triangle"),
    TAROT_CELTIC_CROSS("tarot_celtic_cross", "凯尔特十字", "Celtic Cross"),
    DAILY_FORTUNE("daily_fortune", "今日运势", "Daily Fortune"),
    XIAO_LIU_REN("xiao_liu_ren", "小六壬", "Xiao Liu Ren"),
    COMPASS("compass", "罗盘", "Compass"),
    PULSE("pulse", "把脉", "Pulse Diagnosis"),
    MUYU("muyu", "腕上木鱼", "Wooden Fish"),
    ARCHIVES("archives", "归档", "Archives"),
    BROWSE("browse", "浏览", "Browse");

    companion object {
        val DEFAULT_ORDER = listOf(
            SIX_YAO,
            MEI_HUA,
            DESTINY_CHART,
            TAROT_ONE,
            TAROT_THREE,
            TAROT_HOLY_TRIANGLE,
            TAROT_CELTIC_CROSS,
            DAILY_FORTUNE,
            XIAO_LIU_REN,
            COMPASS,
            PULSE,
            MUYU,
            ARCHIVES,
            BROWSE,
        )

        fun fromId(id: String): HomeFeature? = entries.find { it.id == id }
    }
}

data class AppSettings(
    val screenMode: ScreenMode = ScreenMode.AUTO,
    val contentSize: ContentSize = ContentSize.STANDARD,
    val animationsEnabled: Boolean = true,
    val rotaryScrollingEnabled: Boolean = true,
    val hapticFeedbackEnabled: Boolean = true,
    val hapticIntensity: HapticIntensity = HapticIntensity.STANDARD,
    val language: AppLanguage = AppLanguage.CHINESE,
    val homeOrder: List<HomeFeature> = HomeFeature.DEFAULT_ORDER,
    val hiddenHomeFeatures: Set<HomeFeature> = emptySet(),
    val hasCompletedOnboarding: Boolean = false,
    val userBirthDate: String? = null,
    val userBirthHour: Int? = null,
    val userGender: BaziGender = BaziGender.MALE,
    val keepScreenOnEnabled: Boolean = false,
    val compassTrueNorthEnabled: Boolean = false,
    val compassDeclination: Float = 0f,
    val tarotReversedEnabled: Boolean = true,
    val tarotMajorArcanaOnly: Boolean = false,
    val muyuTotalCount: Long = 0L,
    val scalingListEnabled: Boolean = true,
    val aiNetworkMode: AiNetworkMode = AiNetworkMode.LOCAL,
    val aiProvider: AiProvider = AiProvider.DEEPSEEK,
    val aiCustomBaseUrl: String = "",
    val aiCustomModel: String = "",
    val aiApiKey: String = "",
    val isAiCredentialUnavailable: Boolean = false,
) {
    companion object {
        val DEFAULT = AppSettings()
    }

    val effectiveAiBaseUrl: String
        get() = if (aiProvider == AiProvider.CUSTOM) aiCustomBaseUrl.trim() else aiProvider.defaultBaseUrl

    val effectiveAiModel: String
        get() = if (aiProvider == AiProvider.CUSTOM) aiCustomModel.trim() else aiProvider.defaultModel

    val isAiConfigured: Boolean
        get() = aiApiKey.isNotBlank()

    fun maskedApiKey(): String {
        val key = aiApiKey.trim()
        if (key.isBlank()) return ""
        return if (key.length <= 4) "••••" else "••••" + key.takeLast(4)
    }

    val isBaziConfigured: Boolean
        get() = !userBirthDate.isNullOrBlank()

    fun resolvedBaziProfile(): BaziProfile? {
        val dateStr = userBirthDate?.trim() ?: return null
        val date = runCatching { LocalDate.parse(dateStr) }.getOrNull() ?: return null
        return runCatching {
            BaziEngine.calculate(
                birthDate = date,
                birthHour = userBirthHour,
                gender = userGender,
            )
        }.getOrNull()
    }

    fun resolvedScreenShape(isRoundDevice: Boolean): ScreenShape =
        when (screenMode) {
            ScreenMode.AUTO -> if (isRoundDevice) ScreenShape.ROUND else ScreenShape.SQUARE
            ScreenMode.ROUND -> ScreenShape.ROUND
            ScreenMode.SQUARE -> ScreenShape.SQUARE
        }

    fun effectiveHomeOrder(): List<HomeFeature> {
        val seen = mutableSetOf<HomeFeature>()
        val result = mutableListOf<HomeFeature>()
        for (item in homeOrder) {
            if (seen.add(item)) {
                result.add(item)
            }
        }
        for (item in HomeFeature.DEFAULT_ORDER) {
            if (seen.add(item)) {
                result.add(item)
            }
        }
        return result
    }

    fun visibleHomeFeatures(): List<HomeFeature> {
        return effectiveHomeOrder().filterNot { hiddenHomeFeatures.contains(it) }
    }
}

enum class ScreenShape {
    ROUND,
    SQUARE,
}

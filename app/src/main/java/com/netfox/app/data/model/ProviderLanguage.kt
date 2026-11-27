package com.netfox.app.data.model

/**
 * Language filters shown in the Streaming Hub.
 *
 * A provider carrying a language means the provider *offers content* in that
 * language somewhere — it does NOT mean every title on the provider has that
 * audio/subtitle track.
 */
enum class ProviderLanguage(val id: String, val displayName: String) {
    ENGLISH("english", "English"),
    HINDI("hindi", "Hindi"),
    BENGALI("bengali", "Bengali"),
    TAMIL("tamil", "Tamil"),
    TELUGU("telugu", "Telugu"),
    MALAYALAM("malayalam", "Malayalam"),
    KANNADA("kannada", "Kannada"),
    JAPANESE("japanese", "Japanese"),
    KOREAN("korean", "Korean"),
    CHINESE("chinese", "Chinese"),
    THAI("thai", "Thai"),
    TURKISH("turkish", "Turkish"),
    ARABIC("arabic", "Arabic"),
    SPANISH("spanish", "Spanish"),
    FRENCH("french", "French");

    companion object {
        fun fromId(id: String): ProviderLanguage? = values().firstOrNull { it.id == id }
    }
}
package dev.kevin.kit.i18n

/**
 * Langues du jeu : le français d'origine et les dix langues étrangères les plus parlées au monde
 * (locuteurs natifs et seconds, classement Ethnologue). Le français y figure déjà : l'indonésien
 * complète les dix.
 *
 * [code] est le code ISO 639-1 du dossier de ressources (`values-xx`). [nativeName] s'affiche
 * toujours dans sa propre langue, pour que chacun reconnaisse la sienne quelle que soit la langue en cours.
 */
enum class AppLanguage(
    val code: String,
    val nativeName: String,
    /** Écriture de droite à gauche (arabe, ourdou) : l'interface est mise en miroir. */
    val isRtl: Boolean = false,
    /** Écriture latine couverte par les polices du jeu ; sinon, police du système (CJK, devanagari, bengali, arabe, cyrillique). */
    val usesLatinScript: Boolean = true,
) {
    FRENCH("fr", "Français"),
    ENGLISH("en", "English"),
    MANDARIN("zh", "中文", usesLatinScript = false),
    HINDI("hi", "हिन्दी", usesLatinScript = false),
    SPANISH("es", "Español"),
    ARABIC("ar", "العربية", isRtl = true, usesLatinScript = false),
    BENGALI("bn", "বাংলা", usesLatinScript = false),
    PORTUGUESE("pt", "Português"),
    RUSSIAN("ru", "Русский", usesLatinScript = false),
    URDU("ur", "اردو", isRtl = true, usesLatinScript = false),
    INDONESIAN("id", "Bahasa Indonesia"),
    ;

    companion object {
        /** Langue des textes d'origine : celle qu'on affiche quand la langue du système n'est pas proposée. */
        val DEFAULT = FRENCH

        /** Codes hérités que certains systèmes renvoient encore (Android : « in » pour l'indonésien). */
        private val aliases = mapOf("in" to INDONESIAN)

        /**
         * Langue proposée qui correspond à une étiquette du système (`pt-BR`, `zh_Hans_CN`, `in_ID`…),
         * ou null si le jeu ne la parle pas.
         */
        fun fromTag(tag: String?): AppLanguage? {
            val language =
                tag
                    ?.trim()
                    ?.substringBefore('-')
                    ?.substringBefore('_')
                    ?.lowercase()
                    ?.takeIf { it.isNotEmpty() }
                    ?: return null
            return aliases[language] ?: entries.firstOrNull { it.code == language }
        }

        /** Langue à afficher : le choix du joueur s'il existe, sinon celle de l'appareil, sinon le français. */
        fun resolve(
            choice: AppLanguage?,
            systemTag: String?,
        ): AppLanguage = choice ?: fromTag(systemTag) ?: DEFAULT
    }
}

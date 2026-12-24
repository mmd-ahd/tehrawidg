package app.tehrawidg.domain.design

/** The places in Tehran that have been drawn. [key] is their name in `art/app/scenes.json`. */
enum class Landmark {
    AZADI, MILAD, TABIAT, DAMAVAND, VALIASR, BAZAAR, GOLESTAN, DARBAND;

    val key get() = name.lowercase()
}

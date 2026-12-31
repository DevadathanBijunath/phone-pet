package dev.phonepet.pets

/** Little things to wear. Each one is a present for a number of good days, and it is never taken back. */
enum class Wear(val goodDays: Int, val onHead: Boolean) {
    SCARF(1, false),
    FLOWER(3, true),
    GLASSES(5, false),
    BOW(7, true),
    BEANIE(10, true),
    CROWN(14, true);

    companion object {
        fun earned(goodDays: Int) = entries.filter { goodDays >= it.goodDays }
        fun called(name: String?) = entries.find { it.name == name }
    }
}

/** How a pet looks: the animal, its colours and what it wears. */
data class Outfit(
    val species: Species = BUNNY,
    val coat: Coat = species.coats.first(),
    val wear: Wear? = null,
)

package com.eightbitstack.plateful

/** What everyone starts with. The first three ids are what items were saved with before sections existed. */
val DEFAULT_SECTIONS = listOf(
    KitchenSection("fridge", "Fridge"),
    KitchenSection("freezer", "Freezer"),
    KitchenSection("pantry", "Pantry"),
    KitchenSection("spices", "Spice rack")
)

/** The same for names that differ only in capitals, spaces or a simple plural of the last word.
 *  Only for comparing: it is not always a real word. */
fun nameKey(name: String): String {
    val words = name.lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (words.isEmpty()) return ""
    return (words.dropLast(1) + singular(words.last())).joinToString(" ")
}

private fun singular(word: String): String = when {
    word.length <= 3 || word.endsWith("ss") -> word
    word.endsWith("ies") && word.length > 4 -> word.dropLast(3) + "y"
    listOf("ches", "shes", "sses", "xes", "oes").any { word.endsWith(it) } -> word.dropLast(2)
    word.endsWith("s") -> word.dropLast(1)
    else -> word
}

/** The section with this id, or the first one, so nothing is ever hidden. */
fun PlatefulState.sectionOrFirst(id: String?): KitchenSection = sections.firstOrNull { it.id == id } ?: sections.first()

fun PlatefulState.sectionOf(item: FridgeItem): KitchenSection = sectionOrFirst(item.location)

/** Where an item of this name last lived, or the first section. */
fun PlatefulState.sectionFor(name: String): KitchenSection = sectionOrFirst(places[nameKey(name)])

/** Dated items first, soonest on top, then by name. */
fun PlatefulState.itemsIn(sectionId: String): List<FridgeItem> = fridge
    .filter { sectionOf(it).id == sectionId }
    .sortedWith(compareBy({ it.expiry.ifEmpty { "9999" } }, { it.name.lowercase() }))

/** An item of this name that need not be bought: not running low, and not past its date on [today]. */
fun PlatefulState.itemAtHome(name: String, today: String): FridgeItem? {
    val key = nameKey(name)
    return fridge.firstOrNull { !it.low && (it.expiry.isEmpty() || it.expiry >= today) && nameKey(it.name) == key }
}

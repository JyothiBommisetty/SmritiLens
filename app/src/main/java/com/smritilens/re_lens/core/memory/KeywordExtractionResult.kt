package com.smritilens.re_lens.core.memory

/**
 * Immutable, deterministic outcome of [KeywordExtractionEngine.extract].
 *
 * [keywords] is the full deduplicated index; the typed lists regroup the same
 * entities by category. All lists are sorted (mentions descending, then value
 * ascending), so identical inputs produce identical results.
 *
 * @property keywords the flat keyword index, every entry tagged with a type
 * @property people person entities
 * @property places place entities
 * @property dates date entities
 * @property times time entities
 * @property actions action entities
 * @property topics topic entities
 * @property processingTimeMillis wall-clock milliseconds spent extracting
 */
data class KeywordExtractionResult(
    val keywords: List<ExtractedKeyword>,
    val people: List<ExtractedEntity>,
    val places: List<ExtractedEntity>,
    val dates: List<ExtractedEntity>,
    val times: List<ExtractedEntity>,
    val actions: List<ExtractedEntity>,
    val topics: List<ExtractedEntity>,
    val processingTimeMillis: Long
)

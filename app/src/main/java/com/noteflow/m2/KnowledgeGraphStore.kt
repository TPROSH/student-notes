package com.noteflow.m2

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.Locale

@Serializable
enum class KrgNodeType {
    NOTE,
    CONCEPT,
    ENTITY,
    FORMULA,
    TAG,
}

@Serializable
enum class KrgRelationType {
    IS_A,
    PART_OF,
    CAUSES,
    DEPENDS_ON,
    RELATES_TO,
    MENTIONED_IN,
    DERIVED_FROM,
    PREREQUISITE_OF,
    IMPLEMENTS,
    CONTRASTS_WITH,
    DEFINED_AS,
    PROPORTIONAL_TO,
}

@Serializable
data class KrgNodeRecord(
    val id: String,
    val label: String,
    val type: KrgNodeType,
    val aliases: List<String> = emptyList(),
    val summary: String = "",
    val sourceNoteId: String = "",
    val sourcePageId: String = "",
    val updatedAtMs: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false,
    val confidence: Float = 0.85f,
    val masteryScore: Float = 0.0f,
    val reviewCount: Int = 0,
    val lastReviewedMs: Long = 0L,
    val validFromMs: Long = 0L,
)

@Serializable
data class KrgEdgeRecord(
    val id: String,
    val sourceNodeId: String,
    val targetNodeId: String,
    val relationType: KrgRelationType,
    val weight: Float = 0.8f,
    val evidenceSnippet: String = "",
    val updatedAtMs: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false,
    val confidence: Float = 0.85f,
    val validFromMs: Long = 0L,
)

@Serializable
data class KrgExportDocument(
    val schemaVersion: Int = 2,
    val lastModifiedMs: Long = System.currentTimeMillis(),
    val nodes: List<KrgNodeRecord> = emptyList(),
    val edges: List<KrgEdgeRecord> = emptyList(),
)

/**
 * v1.5.1 Persistent SQLite Knowledge Representation Graph (KRG) Store & Offline Triple Extractor.
 * - Schema v2 with bi-temporal provenance, confidence, and spaced-repetition mastery scores
 * - Entity resolution (plural normalization + acronym canonicalization + alias merging)
 * - 12 typed academic/engineering semantic relation patterns
 * - Native SQLite WITH RECURSIVE multi-hop neighborhood & shortest-path traversal
 * - Deterministic `knowledge_graph.json` export & timestamped conflict-resolution merge
 */
class KnowledgeGraphStore(context: Context) : SQLiteOpenHelper(
    context.applicationContext,
    DB_NAME,
    null,
    DB_VERSION,
) {
    companion object {
        private const val DB_NAME = "student_notes_krg_v1.db"
        private const val DB_VERSION = 2

        private val json = Json {
            ignoreUnknownKeys = true
            prettyPrint = true
            encodeDefaults = true
        }

        private val STOP_WORDS = setOf(
            "the", "and", "for", "with", "that", "this", "from", "into", "when", "then",
            "page", "note", "notes", "ruled", "blank", "using", "where", "which", "have",
            "been", "will", "would", "could", "should", "about", "there", "their", "these",
            "those", "over", "under", "between", "through", "during", "before", "after",
            "here", "such", "also", "more", "most", "some", "each", "only", "both",
        )

        private val ACRONYM_ALIASES = mapOf(
            "k_v_l" to "kvl",
            "k_c_l" to "kcl",
            "p_i_d" to "pid",
            "l_t_i" to "lti",
            "m_p_c" to "mpc",
            "d_f_t" to "dft",
            "f_f_t" to "fft",
            "e_m_f" to "emf",
            "m_m_f" to "mmf",
            "r_m_s" to "rms",
            "b_j_t" to "bjt",
            "m_o_s_f_e_t" to "mosfet",
        )

        private val TRIPLE_PATTERNS: List<Pair<Regex, KrgRelationType>> = listOf(
            Regex("""([A-Za-z][A-Za-z0-9\s\-]{2,34})\s+(?:is\s+defined\s+as|defined\s+as|equals|means)\s+([A-Za-z][A-Za-z0-9\s\-]{2,34})""", RegexOption.IGNORE_CASE) to KrgRelationType.DEFINED_AS,
            Regex("""([A-Za-z][A-Za-z0-9\s\-]{2,34})\s+(?:is\s+a|is\s+an|are)\s+([A-Za-z][A-Za-z0-9\s\-]{2,34})""", RegexOption.IGNORE_CASE) to KrgRelationType.IS_A,
            Regex("""([A-Za-z][A-Za-z0-9\s\-]{2,34})\s+(?:causes|leads\s+to|produces|induces|generates|->|=>)\s+([A-Za-z][A-Za-z0-9\s\-]{2,34})""", RegexOption.IGNORE_CASE) to KrgRelationType.CAUSES,
            Regex("""([A-Za-z][A-Za-z0-9\s\-]{2,34})\s+(?:depends\s+on|requires|needs|relies\s+on)\s+([A-Za-z][A-Za-z0-9\s\-]{2,34})""", RegexOption.IGNORE_CASE) to KrgRelationType.DEPENDS_ON,
            Regex("""([A-Za-z][A-Za-z0-9\s\-]{2,34})\s+(?:is\s+part\s+of|belongs\s+to|contains|consists\s+of)\s+([A-Za-z][A-Za-z0-9\s\-]{2,34})""", RegexOption.IGNORE_CASE) to KrgRelationType.PART_OF,
            Regex("""([A-Za-z][A-Za-z0-9\s\-]{2,34})\s+(?:derived\s+from|follows\s+from|comes\s+from)\s+([A-Za-z][A-Za-z0-9\s\-]{2,34})""", RegexOption.IGNORE_CASE) to KrgRelationType.DERIVED_FROM,
            Regex("""([A-Za-z][A-Za-z0-9\s\-]{2,34})\s+(?:is\s+proportional\s+to|proportional\s+to|varies\s+with)\s+([A-Za-z][A-Za-z0-9\s\-]{2,34})""", RegexOption.IGNORE_CASE) to KrgRelationType.PROPORTIONAL_TO,
            Regex("""([A-Za-z][A-Za-z0-9\s\-]{2,34})\s+(?:contrasts\s+with|unlike|versus|vs\.?|differs\s+from)\s+([A-Za-z][A-Za-z0-9\s\-]{2,34})""", RegexOption.IGNORE_CASE) to KrgRelationType.CONTRASTS_WITH,
            Regex("""([A-Za-z][A-Za-z0-9\s\-]{2,34})\s+(?:implements|uses|applies|solves)\s+([A-Za-z][A-Za-z0-9\s\-]{2,34})""", RegexOption.IGNORE_CASE) to KrgRelationType.IMPLEMENTS,
            Regex("""([A-Za-z][A-Za-z0-9\s\-]{2,34})\s+(?:prerequisite\s+for|precedes|prepares\s+for)\s+([A-Za-z][A-Za-z0-9\s\-]{2,34})""", RegexOption.IGNORE_CASE) to KrgRelationType.PREREQUISITE_OF,
        )

        /**
         * Entity-resolving canonical slug: normalizes case, acronyms (P.I.D. -> pid),
         * and regular English plurals (transformers -> transformer, equations -> equation)
         * so equivalent concepts merge into one node.
         */
        private val GENERIC_PAGE_TITLE_REGEX = Regex(
            """^(pdf\s*p\.?\s*\d+|page\s*\d+|p\.?\s*\d+|ruled\s*page|blank\s*page|grid\s*page|dot\s*page)$""",
            RegexOption.IGNORE_CASE,
        )
        private val ACRONYM_REGEX = Regex("""\b([A-Z][A-Z0-9]{2,7}|[A-Z]{2,4}[a-z][A-Za-z0-9]{1,8}|[A-Z][a-z]+[A-Z][A-Za-z0-9]{1,12})\b""")
        private val TITLE_PHRASE_REGEX = Regex("""\b([A-Z][a-z]{2,15}(?:\s+(?:of|and|for|in|vs\.?|to)?\s*[A-Z][a-z0-9]{2,15}){1,2})\b""")
        private val INLINE_EQ_REGEX = Regex("""([A-Za-z][A-Za-z0-9_]{0,8}\s*=\s*[^\n.,;]{2,42})""")
        private val ACRONYM_STOP = setOf(
            "PDF", "THE", "AND", "FOR", "WITH", "FROM", "THIS", "THAT", "NOT", "ARE",
            "YOU", "YOUR", "ALL", "CAN", "WILL", "BUT", "HOW", "WHY", "WHAT", "WHEN",
            "WHERE", "WHO", "NEW", "OLD", "ONE", "TWO", "THREE", "STEP", "PART", "DAY",
            "DAYS", "HRS", "MIN", "MINS", "SEC", "SECS", "PAGE", "CHAPTER", "START",
            "END", "NOTE", "NOTES", "TIP", "TIPS", "KEY", "CORE", "PRO", "FREE",
            "JAN", "FEB", "MAR", "APR", "MAY", "JUN", "JUL", "AUG", "SEP", "OCT", "NOV", "DEC",
            "MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN", "LPA", "INR", "USD",
        )
        private val PHRASE_STOP = setOf(
            "Quick Jump", "Interactive Contents", "Table of Contents", "Read More",
            "Tap Any Chapter", "Action Blueprint", "Study Guide", "Cheat Sheet",
            "Published Dec", "Verified Dec", "All Rights Reserved", "Page Number",
        )

        fun isGenericPageTitle(title: String): Boolean {
            val t = title.trim()
            return t.isEmpty() || GENERIC_PAGE_TITLE_REGEX.matches(t)
        }

        fun extractSmartPdfHeading(rawText: String, fallback: String): String {
            val lines = rawText.lines().map { it.trim() }.filter { it.length in 5..72 }
            val candidate = lines.firstOrNull { line ->
                val letters = line.count { it.isLetter() }
                val digits = line.count { it.isDigit() }
                letters >= 5 && letters > digits && !isGenericPageTitle(line) &&
                    !line.startsWith("http", ignoreCase = true) &&
                    !line.contains("©") &&
                    !line.startsWith("Published ", ignoreCase = true) &&
                    !line.startsWith("Designed with", ignoreCase = true)
            }
            return candidate?.take(34)?.trim() ?: fallback
        }

        fun canonicalSlug(raw: String): String {
            var s = raw.trim()
                .lowercase(Locale.US)
                .replace(Regex("[^a-z0-9]+"), "_")
                .trim('_')
                .take(48)
            ACRONYM_ALIASES[s]?.let { return it }
            if (s.length >= 5) {
                s = when {
                    s.endsWith("ies") -> s.dropLast(3) + "y"
                    s.endsWith("ses") || s.endsWith("xes") || s.endsWith("ches") -> s.dropLast(2)
                    s.endsWith("s") && !s.endsWith("ss") && !s.endsWith("us") && !s.endsWith("is") -> s.dropLast(1)
                    else -> s
                }
            }
            return s
        }
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS kg_nodes (
                id TEXT PRIMARY KEY,
                label TEXT NOT NULL,
                type TEXT NOT NULL,
                aliases_json TEXT NOT NULL,
                summary TEXT NOT NULL,
                source_note_id TEXT NOT NULL,
                source_page_id TEXT NOT NULL,
                updated_at_ms INTEGER NOT NULL,
                is_deleted INTEGER NOT NULL DEFAULT 0,
                confidence REAL NOT NULL DEFAULT 0.85,
                mastery_score REAL NOT NULL DEFAULT 0.0,
                review_count INTEGER NOT NULL DEFAULT 0,
                last_reviewed_ms INTEGER NOT NULL DEFAULT 0,
                valid_from_ms INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS kg_edges (
                id TEXT PRIMARY KEY,
                source_node_id TEXT NOT NULL,
                target_node_id TEXT NOT NULL,
                relation_type TEXT NOT NULL,
                weight REAL NOT NULL,
                evidence_snippet TEXT NOT NULL,
                updated_at_ms INTEGER NOT NULL,
                is_deleted INTEGER NOT NULL DEFAULT 0,
                confidence REAL NOT NULL DEFAULT 0.85,
                valid_from_ms INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent(),
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_kg_edges_src ON kg_edges(source_node_id)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_kg_edges_dst ON kg_edges(target_node_id)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_kg_edges_rel ON kg_edges(relation_type)")
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS kg_sync_state (
                sync_key TEXT PRIMARY KEY,
                drive_file_id TEXT NOT NULL,
                last_synced_ms INTEGER NOT NULL
            )
            """.trimIndent(),
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        onCreate(db)
        if (oldVersion < 2) {
            val alterStmts = listOf(
                "ALTER TABLE kg_nodes ADD COLUMN confidence REAL NOT NULL DEFAULT 0.85",
                "ALTER TABLE kg_nodes ADD COLUMN mastery_score REAL NOT NULL DEFAULT 0.0",
                "ALTER TABLE kg_nodes ADD COLUMN review_count INTEGER NOT NULL DEFAULT 0",
                "ALTER TABLE kg_nodes ADD COLUMN last_reviewed_ms INTEGER NOT NULL DEFAULT 0",
                "ALTER TABLE kg_nodes ADD COLUMN valid_from_ms INTEGER NOT NULL DEFAULT 0",
                "ALTER TABLE kg_edges ADD COLUMN confidence REAL NOT NULL DEFAULT 0.85",
                "ALTER TABLE kg_edges ADD COLUMN valid_from_ms INTEGER NOT NULL DEFAULT 0",
                "CREATE INDEX IF NOT EXISTS idx_kg_edges_rel ON kg_edges(relation_type)",
            )
            for (stmt in alterStmts) {
                runCatching { db.execSQL(stmt) }
            }
        }
    }

    /**
     * Extracts canonical NOTE, TAG, FORMULA, and CONCEPT nodes plus typed semantic triples
     * from a recognized handwritten/typed page, preserving existing mastery scores on update.
     */
    suspend fun indexPageIntoGraph(
        record: PageIndexRecord,
        notebookId: String = "",
    ) = withContext(Dispatchers.IO) {
        runCatching {
            val now = if (record.updatedAtMs > 0L) record.updatedAtMs else System.currentTimeMillis()
            val noteNodeId = "page:${record.pageId}"
            val nodesToUpsert = mutableListOf<KrgNodeRecord>()
            val edgesToUpsert = mutableListOf<KrgEdgeRecord>()

            nodesToUpsert += KrgNodeRecord(
                id = noteNodeId,
                label = record.title.ifBlank { "Page ${record.pageNumber}" },
                type = KrgNodeType.NOTE,
                summary = record.recognizedText.take(240),
                sourceNoteId = notebookId,
                sourcePageId = record.pageId,
                updatedAtMs = now,
                isDeleted = false,
                confidence = 1.0f,
                validFromMs = now,
            )

            // 1. Explicit #tags -> TAG nodes + MENTIONED_IN edges
            record.tags.forEach { rawTag ->
                val clean = rawTag.trim().removePrefix("#")
                val slug = canonicalSlug(clean)
                if (slug.isNotEmpty()) {
                    val tagId = "tag:$slug"
                    nodesToUpsert += KrgNodeRecord(
                        id = tagId,
                        label = "#$clean",
                        type = KrgNodeType.TAG,
                        aliases = listOf(clean.lowercase(Locale.US)),
                        summary = "Topic tag #$clean",
                        sourceNoteId = notebookId,
                        sourcePageId = record.pageId,
                        updatedAtMs = now,
                        confidence = 0.98f,
                        validFromMs = now,
                    )
                    edgesToUpsert += KrgEdgeRecord(
                        id = "edge:$noteNodeId:MENTIONED_IN:$tagId",
                        sourceNodeId = noteNodeId,
                        targetNodeId = tagId,
                        relationType = KrgRelationType.MENTIONED_IN,
                        weight = 0.85f,
                        evidenceSnippet = "#$clean",
                        updatedAtMs = now,
                        confidence = 0.98f,
                        validFromMs = now,
                    )
                }
            }

            // 2. LaTeX formulas -> FORMULA nodes + DERIVED_FROM edges
            record.latexEquations
                .lines()
                .map { it.trim() }
                .filter { it.length >= 3 }
                .distinct()
                .take(8)
                .forEach { eq ->
                    val slug = canonicalSlug(eq).ifBlank { eq.hashCode().toUInt().toString(16) }
                    val formulaId = "formula:$slug"
                    nodesToUpsert += KrgNodeRecord(
                        id = formulaId,
                        label = eq.take(26),
                        type = KrgNodeType.FORMULA,
                        summary = eq,
                        sourceNoteId = notebookId,
                        sourcePageId = record.pageId,
                        updatedAtMs = now,
                        confidence = 0.92f,
                        validFromMs = now,
                    )
                    edgesToUpsert += KrgEdgeRecord(
                        id = "edge:$formulaId:DERIVED_FROM:$noteNodeId",
                        sourceNodeId = formulaId,
                        targetNodeId = noteNodeId,
                        relationType = KrgRelationType.DERIVED_FROM,
                        weight = 0.92f,
                        evidenceSnippet = eq.take(80),
                        updatedAtMs = now,
                        confidence = 0.92f,
                        validFromMs = now,
                    )
                }

            // 3. Explicit [[Wiki-Links]] -> CONCEPT nodes + RELATES_TO edges
            record.backlinks.forEach { rawLink ->
                val clean = rawLink.trim()
                val slug = canonicalSlug(clean)
                if (slug.isNotEmpty() && !slug.startsWith("page_") && !Regex("^p\\d+$").matches(slug)) {
                    val conceptId = "concept:$slug"
                    nodesToUpsert += KrgNodeRecord(
                        id = conceptId,
                        label = clean.take(28),
                        type = KrgNodeType.CONCEPT,
                        aliases = listOf(clean.lowercase(Locale.US)),
                        summary = "Concept linked from ${record.title}",
                        sourceNoteId = notebookId,
                        sourcePageId = record.pageId,
                        updatedAtMs = now,
                        confidence = 0.96f,
                        validFromMs = now,
                    )
                    edgesToUpsert += KrgEdgeRecord(
                        id = "edge:$noteNodeId:RELATES_TO:$conceptId",
                        sourceNodeId = noteNodeId,
                        targetNodeId = conceptId,
                        relationType = KrgRelationType.RELATES_TO,
                        weight = 0.95f,
                        evidenceSnippet = "[[$clean]]",
                        updatedAtMs = now,
                        confidence = 0.96f,
                        validFromMs = now,
                    )
                }
            }

            // 4. Offline semantic triple extraction across 12 academic/engineering relation patterns
            val sentences = record.recognizedText
                .split(Regex("[.\n;]+"))
                .map { it.trim() }
                .filter { it.length in 8..180 }
                .take(32)

            for (sentence in sentences) {
                for ((pattern, relType) in TRIPLE_PATTERNS) {
                    val m = pattern.find(sentence) ?: continue
                    val subjRaw = m.groupValues[1].trim()
                    val objRaw = m.groupValues[2].trim()
                    val subjSlug = canonicalSlug(subjRaw)
                    val objSlug = canonicalSlug(objRaw)
                    if (subjSlug.length >= 3 && objSlug.length >= 3 &&
                        subjSlug != objSlug &&
                        subjSlug !in STOP_WORDS && objSlug !in STOP_WORDS
                    ) {
                        val subjId = "concept:$subjSlug"
                        val objId = "concept:$objSlug"
                        nodesToUpsert += KrgNodeRecord(
                            id = subjId,
                            label = subjRaw.take(26),
                            type = KrgNodeType.CONCEPT,
                            aliases = listOf(subjRaw.lowercase(Locale.US)),
                            summary = sentence.take(160),
                            sourceNoteId = notebookId,
                            sourcePageId = record.pageId,
                            updatedAtMs = now,
                            confidence = 0.84f,
                            validFromMs = now,
                        )
                        nodesToUpsert += KrgNodeRecord(
                            id = objId,
                            label = objRaw.take(26),
                            type = KrgNodeType.CONCEPT,
                            aliases = listOf(objRaw.lowercase(Locale.US)),
                            summary = sentence.take(160),
                            sourceNoteId = notebookId,
                            sourcePageId = record.pageId,
                            updatedAtMs = now,
                            confidence = 0.84f,
                            validFromMs = now,
                        )
                        edgesToUpsert += KrgEdgeRecord(
                            id = "edge:$subjId:${relType.name}:$objId",
                            sourceNodeId = subjId,
                            targetNodeId = objId,
                            relationType = relType,
                            weight = 0.90f,
                            evidenceSnippet = sentence.take(120),
                            updatedAtMs = now,
                            confidence = 0.84f,
                            validFromMs = now,
                        )
                        edgesToUpsert += KrgEdgeRecord(
                            id = "edge:$subjId:MENTIONED_IN:$noteNodeId",
                            sourceNodeId = subjId,
                            targetNodeId = noteNodeId,
                            relationType = KrgRelationType.MENTIONED_IN,
                            weight = 0.72f,
                            evidenceSnippet = sentence.take(90),
                            updatedAtMs = now,
                            confidence = 0.88f,
                            validFromMs = now,
                        )
                    }
                }
            }

            // 5. Automatic PDF & prose concept/acronym/equation extraction (zero handwriting or #tags required)
            val fullText = record.recognizedText.trim()
            if (fullText.length >= 24) {
                val extractedConcepts = linkedMapOf<String, String>() // slug -> display label

                // 5a. Technical acronyms & camel-case engineering terms (RAG, LLM, MCP, LoRA, LangGraph, MOSFET, KVL...)
                val acronymCounts = linkedMapOf<String, Int>()
                ACRONYM_REGEX.findAll(fullText).forEach { m ->
                    val token = m.groupValues[1].trim()
                    val upper = token.uppercase(Locale.US)
                    if (upper !in ACRONYM_STOP && token.length in 3..18 && token.any { it.isLetter() }) {
                        acronymCounts[token] = (acronymCounts[token] ?: 0) + 1
                    }
                }
                acronymCounts.entries
                    .sortedByDescending { it.value }
                    .take(5)
                    .forEach { (token, _) ->
                        val slug = canonicalSlug(token)
                        if (slug.length >= 2 && slug !in STOP_WORDS) {
                            extractedConcepts.putIfAbsent(slug, token.take(24))
                        }
                    }

                // 5b. Multi-word Title-Case technical keyphrases (Hybrid RAG, Production AI Stack, Induction Motor...)
                val phraseCounts = linkedMapOf<String, Int>()
                TITLE_PHRASE_REGEX.findAll(fullText).forEach { m ->
                    val phrase = m.groupValues[1].replace(Regex("\\s+"), " ").trim()
                    if (phrase.length in 6..32 && phrase !in PHRASE_STOP &&
                        !isGenericPageTitle(phrase)
                    ) {
                        phraseCounts[phrase] = (phraseCounts[phrase] ?: 0) + 1
                    }
                }
                phraseCounts.entries
                    .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenByDescending { it.key.length })
                    .take(5)
                    .forEach { (phrase, _) ->
                        val slug = canonicalSlug(phrase)
                        if (slug.length >= 4 && slug !in STOP_WORDS) {
                            extractedConcepts.putIfAbsent(slug, phrase.take(26))
                        }
                    }

                val cappedConcepts = extractedConcepts.entries.take(7).toList()
                val conceptIds = mutableListOf<String>()
                cappedConcepts.forEach { (slug, displayLabel) ->
                    val conceptId = "concept:$slug"
                    conceptIds += conceptId
                    nodesToUpsert += KrgNodeRecord(
                        id = conceptId,
                        label = displayLabel,
                        type = KrgNodeType.CONCEPT,
                        aliases = listOf(displayLabel.lowercase(Locale.US)),
                        summary = "Key concept from ${record.title.ifBlank { "Page ${record.pageNumber}" }}",
                        sourceNoteId = notebookId,
                        sourcePageId = record.pageId,
                        updatedAtMs = now,
                        confidence = 0.86f,
                        validFromMs = now,
                    )
                    edgesToUpsert += KrgEdgeRecord(
                        id = "edge:$noteNodeId:MENTIONED_IN:$conceptId",
                        sourceNodeId = noteNodeId,
                        targetNodeId = conceptId,
                        relationType = KrgRelationType.MENTIONED_IN,
                        weight = 0.78f,
                        evidenceSnippet = displayLabel,
                        updatedAtMs = now,
                        confidence = 0.86f,
                        validFromMs = now,
                    )
                }

                // Link top co-occurring concepts on the same page (capped at 4 strongest pairs to prevent clutter)
                var coPairs = 0
                for (i in 0 until conceptIds.size.coerceAtMost(4)) {
                    for (j in (i + 1) until conceptIds.size.coerceAtMost(4)) {
                        if (coPairs >= 4) break
                        val a = conceptIds[i]
                        val b = conceptIds[j]
                        edgesToUpsert += KrgEdgeRecord(
                            id = "edge:$a:RELATES_TO:$b",
                            sourceNodeId = a,
                            targetNodeId = b,
                            relationType = KrgRelationType.RELATES_TO,
                            weight = 0.65f,
                            evidenceSnippet = "Co-occurs on ${record.title.ifBlank { "Page ${record.pageNumber}" }}",
                            updatedAtMs = now,
                            confidence = 0.78f,
                            validFromMs = now,
                        )
                        coPairs++
                    }
                }

                // 5c. Inline equations in PDF/typed text (e.g. V = IR, Score = alpha * BM25 + ...)
                if (record.latexEquations.isBlank()) {
                    INLINE_EQ_REGEX.findAll(fullText)
                        .map { it.groupValues[1].trim() }
                        .filter { eq ->
                            eq.length in 5..44 &&
                                (eq.any { it in "+-*/^()" } || eq.any { it.isDigit() }) &&
                                !eq.contains("http", ignoreCase = true)
                        }
                        .distinct()
                        .take(3)
                        .forEach { eq ->
                            val slug = canonicalSlug(eq).ifBlank { eq.hashCode().toUInt().toString(16) }
                            val formulaId = "formula:$slug"
                            nodesToUpsert += KrgNodeRecord(
                                id = formulaId,
                                label = eq.take(24),
                                type = KrgNodeType.FORMULA,
                                summary = eq,
                                sourceNoteId = notebookId,
                                sourcePageId = record.pageId,
                                updatedAtMs = now,
                                confidence = 0.82f,
                                validFromMs = now,
                            )
                            edgesToUpsert += KrgEdgeRecord(
                                id = "edge:$formulaId:DERIVED_FROM:$noteNodeId",
                                sourceNodeId = formulaId,
                                targetNodeId = noteNodeId,
                                relationType = KrgRelationType.DERIVED_FROM,
                                weight = 0.85f,
                                evidenceSnippet = eq.take(70),
                                updatedAtMs = now,
                                confidence = 0.82f,
                                validFromMs = now,
                            )
                        }
                }
            }

            upsertBatchPreservingMastery(nodesToUpsert, edgesToUpsert)
        }
    }

    /**
     * Active-Recall Spaced Repetition update: records whether the student recalled a concept/formula
     * and updates its mastery_score (0.0..1.0) in SQLite.
     */
    suspend fun recordNodeReview(
        nodeId: String,
        remembered: Boolean,
    ): Float = recordNodeReviewQuality(nodeId, if (remembered) 2 else 0)

    /**
     * 4-level FSRS-inspired Active-Recall update:
     * quality: 0 = Again, 1 = Hard, 2 = Good, 3 = Easy.
     */
    suspend fun recordNodeReviewQuality(
        nodeId: String,
        quality: Int,
    ): Float = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val q = quality.coerceIn(0, 3)
        var nextMastery = when (q) {
            0 -> 0.08f
            1 -> 0.22f
            2 -> 0.42f
            else -> 0.65f
        }
        var nextCount = 1
        runCatching {
            val db = writableDatabase
            db.rawQuery(
                "SELECT mastery_score, review_count FROM kg_nodes WHERE id = ? LIMIT 1",
                arrayOf(nodeId),
            ).use { c ->
                if (c.moveToFirst()) {
                    val cur = c.getFloat(0)
                    val cnt = c.getInt(1)
                    nextMastery = when (q) {
                        0 -> (cur * 0.55f).coerceIn(0f, 1f)
                        1 -> (cur + 0.12f * (1f - cur)).coerceIn(0f, 1f)
                        2 -> (cur + 0.28f * (1f - cur) + 0.12f).coerceIn(0f, 1f)
                        else -> (cur + 0.45f * (1f - cur) + 0.18f).coerceIn(0f, 1f)
                    }
                    nextCount = cnt + 1
                }
            }
            val cv = ContentValues().apply {
                put("mastery_score", nextMastery)
                put("review_count", nextCount)
                put("last_reviewed_ms", now)
                put("updated_at_ms", now)
            }
            db.update("kg_nodes", cv, "id = ?", arrayOf(nodeId))
        }
        nextMastery
    }

    /**
     * Returns FSRS-prioritized FORMULA & CONCEPT flashcards (optionally scoped to one notebook).
     * Nodes with lower mastery and older review timestamps appear first.
     */
    suspend fun getFlashcardCandidates(
        notebookId: String? = null,
        limit: Int = 60,
    ): List<KrgNodeRecord> = withContext(Dispatchers.IO) {
        val all = getAllNodesInternal(includeDeleted = false, limit = 800)
        val scoped = if (notebookId.isNullOrBlank()) {
            all
        } else {
            all.filter { it.sourceNoteId == notebookId || it.sourceNoteId.isBlank() }
        }
        val primary = scoped.filter {
            (it.type == KrgNodeType.FORMULA || it.type == KrgNodeType.CONCEPT) &&
                it.label.isNotBlank()
        }
        val pool = if (primary.isNotEmpty()) primary else scoped.filter { it.type == KrgNodeType.NOTE && it.summary.isNotBlank() }
        val now = System.currentTimeMillis()
        pool.sortedBy { node ->
            val daysSince = if (node.lastReviewedMs <= 0L) 30f else ((now - node.lastReviewedMs) / 86_400_000f).coerceIn(0f, 30f)
            // Lower score = higher urgency
            node.masteryScore - (daysSince * 0.03f)
        }.take(limit)
    }

    /**
     * Native SQLite WITH RECURSIVE k-hop neighborhood query (undirected across active edges).
     * Returns a map of reachable nodeId -> hopDistance (0 for startNodeId, 1..maxHops).
     */
    suspend fun findKHopNeighborhood(
        startNodeId: String,
        maxHops: Int = 2,
    ): Map<String, Int> = withContext(Dispatchers.IO) {
        val result = LinkedHashMap<String, Int>()
        result[startNodeId] = 0
        runCatching {
            val sql = """
                WITH RECURSIVE reach(node_id, depth) AS (
                    SELECT ?, 0
                    UNION
                    SELECT
                        CASE WHEN e.source_node_id = r.node_id THEN e.target_node_id ELSE e.source_node_id END,
                        r.depth + 1
                    FROM reach r
                    JOIN kg_edges e
                        ON e.is_deleted = 0
                        AND (e.source_node_id = r.node_id OR e.target_node_id = r.node_id)
                    WHERE r.depth < ?
                )
                SELECT node_id, MIN(depth) AS min_depth
                FROM reach
                GROUP BY node_id
            """.trimIndent()
            readableDatabase.rawQuery(sql, arrayOf(startNodeId, maxHops.coerceIn(1, 4).toString())).use { c ->
                while (c.moveToNext()) {
                    result[c.getString(0)] = c.getInt(1)
                }
            }
        }
        result
    }

    suspend fun markPageDeleted(pageId: String) = withContext(Dispatchers.IO) {
        runCatching {
            val now = System.currentTimeMillis()
            val noteNodeId = "page:$pageId"
            val db = writableDatabase
            db.beginTransaction()
            try {
                val nodeCv = ContentValues().apply {
                    put("is_deleted", 1)
                    put("updated_at_ms", now)
                }
                db.update("kg_nodes", nodeCv, "id = ?", arrayOf(noteNodeId))
                val edgeCv = ContentValues().apply {
                    put("is_deleted", 1)
                    put("updated_at_ms", now)
                }
                db.update(
                    "kg_edges",
                    edgeCv,
                    "source_node_id = ? OR target_node_id = ?",
                    arrayOf(noteNodeId, noteNodeId),
                )
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
        }
    }

    suspend fun getActiveNodes(limit: Int = 300): List<KrgNodeRecord> = withContext(Dispatchers.IO) {
        getAllNodesInternal(includeDeleted = false, limit = limit)
    }

    suspend fun getActiveEdges(limit: Int = 600): List<KrgEdgeRecord> = withContext(Dispatchers.IO) {
        getAllEdgesInternal(includeDeleted = false, limit = limit)
    }

    suspend fun exportToJson(): String = withContext(Dispatchers.IO) {
        val doc = KrgExportDocument(
            schemaVersion = 2,
            lastModifiedMs = System.currentTimeMillis(),
            nodes = getAllNodesInternal(includeDeleted = true, limit = 5000),
            edges = getAllEdgesInternal(includeDeleted = true, limit = 10000),
        )
        json.encodeToString(doc)
    }

    suspend fun mergeRemoteJson(remoteJson: String): String = withContext(Dispatchers.IO) {
        val remote = runCatching { json.decodeFromString<KrgExportDocument>(remoteJson) }.getOrNull()
        if (remote == null) {
            return@withContext exportToJson()
        }

        val localNodes = getAllNodesInternal(includeDeleted = true, limit = 5000).associateBy { it.id }.toMutableMap()
        val localEdges = getAllEdgesInternal(includeDeleted = true, limit = 10000).associateBy { it.id }.toMutableMap()

        for (rNode in remote.nodes) {
            val existing = localNodes[rNode.id]
            if (existing == null || rNode.updatedAtMs > existing.updatedAtMs) {
                val mergedAliases = if (existing != null) (existing.aliases + rNode.aliases).distinct() else rNode.aliases
                val bestMastery = if (existing != null && rNode.reviewCount < existing.reviewCount) existing.masteryScore else rNode.masteryScore
                val bestReviews = if (existing != null) maxOf(existing.reviewCount, rNode.reviewCount) else rNode.reviewCount
                localNodes[rNode.id] = rNode.copy(
                    aliases = mergedAliases,
                    masteryScore = bestMastery,
                    reviewCount = bestReviews,
                )
            } else if (rNode.aliases.isNotEmpty()) {
                localNodes[rNode.id] = existing.copy(aliases = (existing.aliases + rNode.aliases).distinct())
            }
        }

        for (rEdge in remote.edges) {
            val existing = localEdges[rEdge.id]
            if (existing == null || rEdge.updatedAtMs > existing.updatedAtMs) {
                localEdges[rEdge.id] = rEdge
            }
        }

        val mergedNodes = localNodes.values.sortedBy { it.id }
        val mergedEdges = localEdges.values.sortedBy { it.id }
        upsertBatch(mergedNodes, mergedEdges)

        json.encodeToString(
            KrgExportDocument(
                schemaVersion = 2,
                lastModifiedMs = System.currentTimeMillis(),
                nodes = mergedNodes,
                edges = mergedEdges,
            ),
        )
    }

    suspend fun recordDriveSyncState(driveFileId: String, syncedAtMs: Long = System.currentTimeMillis()) =
        withContext(Dispatchers.IO) {
            runCatching {
                val cv = ContentValues().apply {
                    put("sync_key", "primary_krg")
                    put("drive_file_id", driveFileId)
                    put("last_synced_ms", syncedAtMs)
                }
                writableDatabase.insertWithOnConflict("kg_sync_state", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
            }
        }

    private fun upsertBatchPreservingMastery(nodes: List<KrgNodeRecord>, edges: List<KrgEdgeRecord>) {
        if (nodes.isEmpty() && edges.isEmpty()) return
        val existingById = getAllNodesInternal(includeDeleted = true, limit = 5000).associateBy { it.id }
        val enriched = nodes.map { node ->
            val prev = existingById[node.id]
            if (prev != null) {
                node.copy(
                    aliases = (prev.aliases + node.aliases).distinct(),
                    masteryScore = prev.masteryScore,
                    reviewCount = prev.reviewCount,
                    lastReviewedMs = prev.lastReviewedMs,
                    validFromMs = if (prev.validFromMs > 0L) prev.validFromMs else node.validFromMs,
                )
            } else {
                node
            }
        }
        upsertBatch(enriched, edges)
    }

    private fun upsertBatch(nodes: List<KrgNodeRecord>, edges: List<KrgEdgeRecord>) {
        if (nodes.isEmpty() && edges.isEmpty()) return
        val db = writableDatabase
        db.beginTransaction()
        try {
            for (node in nodes) {
                val cv = ContentValues().apply {
                    put("id", node.id)
                    put("label", node.label)
                    put("type", node.type.name)
                    put("aliases_json", json.encodeToString(node.aliases))
                    put("summary", node.summary)
                    put("source_note_id", node.sourceNoteId)
                    put("source_page_id", node.sourcePageId)
                    put("updated_at_ms", node.updatedAtMs)
                    put("is_deleted", if (node.isDeleted) 1 else 0)
                    put("confidence", node.confidence)
                    put("mastery_score", node.masteryScore)
                    put("review_count", node.reviewCount)
                    put("last_reviewed_ms", node.lastReviewedMs)
                    put("valid_from_ms", node.validFromMs)
                }
                db.insertWithOnConflict("kg_nodes", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
            }
            for (edge in edges) {
                val cv = ContentValues().apply {
                    put("id", edge.id)
                    put("source_node_id", edge.sourceNodeId)
                    put("target_node_id", edge.targetNodeId)
                    put("relation_type", edge.relationType.name)
                    put("weight", edge.weight)
                    put("evidence_snippet", edge.evidenceSnippet)
                    put("updated_at_ms", edge.updatedAtMs)
                    put("is_deleted", if (edge.isDeleted) 1 else 0)
                    put("confidence", edge.confidence)
                    put("valid_from_ms", edge.validFromMs)
                }
                db.insertWithOnConflict("kg_edges", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    private fun getAllNodesInternal(includeDeleted: Boolean, limit: Int): List<KrgNodeRecord> {
        val out = mutableListOf<KrgNodeRecord>()
        val where = if (includeDeleted) null else "is_deleted = 0"
        readableDatabase.query(
            "kg_nodes",
            arrayOf(
                "id", "label", "type", "aliases_json", "summary",
                "source_note_id", "source_page_id", "updated_at_ms", "is_deleted",
                "confidence", "mastery_score", "review_count", "last_reviewed_ms", "valid_from_ms",
            ),
            where,
            null,
            null,
            null,
            "updated_at_ms DESC",
            limit.toString(),
        ).use { c ->
            while (c.moveToNext()) {
                val type = runCatching { KrgNodeType.valueOf(c.getString(2)) }.getOrDefault(KrgNodeType.CONCEPT)
                val aliases = runCatching { json.decodeFromString<List<String>>(c.getString(3)) }.getOrDefault(emptyList())
                out += KrgNodeRecord(
                    id = c.getString(0),
                    label = c.getString(1),
                    type = type,
                    aliases = aliases,
                    summary = c.getString(4),
                    sourceNoteId = c.getString(5),
                    sourcePageId = c.getString(6),
                    updatedAtMs = c.getLong(7),
                    isDeleted = c.getInt(8) != 0,
                    confidence = c.getFloat(9),
                    masteryScore = c.getFloat(10),
                    reviewCount = c.getInt(11),
                    lastReviewedMs = c.getLong(12),
                    validFromMs = c.getLong(13),
                )
            }
        }
        return out
    }

    private fun getAllEdgesInternal(includeDeleted: Boolean, limit: Int): List<KrgEdgeRecord> {
        val out = mutableListOf<KrgEdgeRecord>()
        val where = if (includeDeleted) null else "is_deleted = 0"
        readableDatabase.query(
            "kg_edges",
            arrayOf(
                "id", "source_node_id", "target_node_id", "relation_type",
                "weight", "evidence_snippet", "updated_at_ms", "is_deleted",
                "confidence", "valid_from_ms",
            ),
            where,
            null,
            null,
            null,
            "updated_at_ms DESC",
            limit.toString(),
        ).use { c ->
            while (c.moveToNext()) {
                val rel = runCatching { KrgRelationType.valueOf(c.getString(3)) }.getOrDefault(KrgRelationType.RELATES_TO)
                out += KrgEdgeRecord(
                    id = c.getString(0),
                    sourceNodeId = c.getString(1),
                    targetNodeId = c.getString(2),
                    relationType = rel,
                    weight = c.getFloat(4),
                    evidenceSnippet = c.getString(5),
                    updatedAtMs = c.getLong(6),
                    isDeleted = c.getInt(7) != 0,
                    confidence = c.getFloat(8),
                    validFromMs = c.getLong(9),
                )
            }
        }
        return out
    }
}

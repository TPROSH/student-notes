package com.noteflow.m2

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

enum class GraphNodeKind {
    PAGE,
    TAG,
    CONCEPT,
    FORMULA,
}

enum class GraphEdgeKind {
    BACKLINK,
    SHARED_TAG,
    SEMANTIC,
    CONCEPT_TRIPLE,
}

data class KnowledgeNode(
    val id: String,
    val label: String,
    val kind: GraphNodeKind,
    val pageIndex: Int? = null,
    val pageId: String? = null,
    val preview: String = "",
    val latexEquations: String = "",
    val tags: List<String> = emptyList(),
    val x: Float = 0f,
    val y: Float = 0f,
    val importance: Float = 0.5f,   // Normalized PageRank centrality (0.0..1.0)
    val communityId: Int = 0,       // Label-propagation topic cluster ID
    val masteryScore: Float = 0f,   // Spaced-repetition mastery (0.0..1.0)
    val reviewCount: Int = 0,
    val degree: Int = 0,
    val sourceNotebookId: String = "",
)

data class KnowledgeEdge(
    val fromId: String,
    val toId: String,
    val kind: GraphEdgeKind,
    val weight: Float = 1f,
    val relationLabel: String = "",
    val evidenceSnippet: String = "",
)

data class GraphStudyInsights(
    val topHubs: List<KnowledgeNode> = emptyList(),
    val weakSpots: List<KnowledgeNode> = emptyList(),
    val isolatedPages: List<KnowledgeNode> = emptyList(),
    val communityCount: Int = 0,
)

data class KnowledgeGraphData(
    val nodes: List<KnowledgeNode>,
    val edges: List<KnowledgeEdge>,
    val insights: GraphStudyInsights = GraphStudyInsights(),
)

/**
 * v1.5.1 100% Offline Knowledge Graph Analytics & Force-Directed Layout Engine.
 * - Combines [[Backlinks]], #Tags, TF-IDF + char 3-gram semantic links, and SQLite KRG triples
 * - Computes offline PageRank centrality (importance) so core study hubs stand out visually
 * - Runs Label-Propagation community detection to group related lecture topics
 * - Generates Study Insights: Top Hubs, Weak/Unreviewed Concepts, and Isolated Pages
 * - Community-aware force-directed layout on Dispatchers.Default
 */
object KnowledgeGraphEngine {

    fun buildGraph(
        manifest: NotebookManifest,
        indexedRecords: List<PageIndexRecord>,
        persistedNodes: List<KrgNodeRecord> = emptyList(),
        persistedEdges: List<KrgEdgeRecord> = emptyList(),
        includeGlobalLibrary: Boolean = false,
        currentNotebookId: String = "",
    ): KnowledgeGraphData {
        val byPageId = indexedRecords.associateBy { it.pageId }
        val persistedById = persistedNodes.associateBy { it.id }
        val nodes = mutableListOf<KnowledgeNode>()
        val edges = mutableListOf<KnowledgeEdge>()

        val activePage = manifest.pages.getOrNull(manifest.activePageIndex)
        val pageNodes = mutableListOf<Pair<Int, PageIndexRecord>>()
        manifest.pages.forEachIndexed { idx, page ->
            val rec = byPageId[page.id]
            if (rec != null || page.id == activePage?.id || idx < 60) {
                val effective = rec ?: PageIndexRecord(
                    pageId = page.id,
                    pageNumber = idx + 1,
                    title = page.label.ifBlank { "Page ${idx + 1}" },
                    recognizedText = "",
                    latexEquations = "",
                    tags = emptyList(),
                    backlinks = emptyList(),
                    updatedAtMs = 0L,
                )
                pageNodes += idx to effective
                val kn = persistedById["page:${page.id}"]
                nodes += KnowledgeNode(
                    id = "page:${page.id}",
                    label = "P${idx + 1}: ${effective.title.take(18)}",
                    kind = GraphNodeKind.PAGE,
                    pageIndex = idx,
                    pageId = page.id,
                    preview = effective.recognizedText,
                    latexEquations = effective.latexEquations,
                    tags = effective.tags,
                    masteryScore = kn?.masteryScore ?: 0f,
                    reviewCount = kn?.reviewCount ?: 0,
                )
            }
        }

        val tagSet = linkedSetOf<String>()
        pageNodes.forEach { (_, rec) ->
            rec.tags.forEach { tag ->
                val clean = tag.trim().lowercase()
                if (clean.isNotEmpty()) {
                    tagSet += clean
                    edges += KnowledgeEdge(
                        fromId = "page:${rec.pageId}",
                        toId = "tag:$clean",
                        kind = GraphEdgeKind.SHARED_TAG,
                        weight = 0.85f,
                        relationLabel = "TAGGED",
                    )
                }
            }
        }
        tagSet.forEach { tag ->
            val kn = persistedById["tag:$tag"]
            nodes += KnowledgeNode(
                id = "tag:$tag",
                label = "#$tag",
                kind = GraphNodeKind.TAG,
                preview = "Pages tagged #$tag",
                masteryScore = kn?.masteryScore ?: 0f,
                reviewCount = kn?.reviewCount ?: 0,
            )
        }

        pageNodes.forEach { (_, rec) ->
            rec.backlinks.forEach { target ->
                val norm = target.lowercase().trim()
                val targetPair = pageNodes.firstOrNull { (idx, candidate) ->
                    candidate.pageId != rec.pageId && (
                        norm == "page ${idx + 1}" ||
                            norm == "p${idx + 1}" ||
                            candidate.title.lowercase().contains(norm)
                        )
                }
                if (targetPair != null) {
                    edges += KnowledgeEdge(
                        fromId = "page:${rec.pageId}",
                        toId = "page:${targetPair.second.pageId}",
                        kind = GraphEdgeKind.BACKLINK,
                        weight = 1.0f,
                        relationLabel = "LINKS TO",
                    )
                }
            }
        }

        // Strip generic boilerplate titles ("PDF p.1", "Page 2") so empty pages never form a fake K_N clique
        val substantiveContent = pageNodes.associate { (_, rec) ->
            val cleanTitle = if (KnowledgeGraphStore.isGenericPageTitle(rec.title)) "" else rec.title
            val combined = "$cleanTitle ${rec.recognizedText} ${rec.latexEquations} ${rec.tags.joinToString(" ")}".trim()
            rec.pageId to combined
        }
        val vectors = substantiveContent.mapValues { (_, text) ->
            if (text.length >= 24) buildTermVector(text) else emptyMap()
        }
        val denseVectors = substantiveContent.mapValues { (_, text) ->
            if (text.length >= 24) OfflineSemanticEmbedder.embed(text) else FloatArray(0)
        }
        // Top-K k-NN sparsification (k = 3, sim >= 0.28f) prevents hairball cliques on multi-page PDFs
        val candidateNeighbors = HashMap<String, MutableList<Pair<String, Float>>>()
        for (i in pageNodes.indices) {
            val idA = pageNodes[i].second.pageId
            if ((substantiveContent[idA]?.length ?: 0) < 24) continue
            for (j in (i + 1) until pageNodes.size) {
                val idB = pageNodes[j].second.pageId
                if ((substantiveContent[idB]?.length ?: 0) < 24) continue
                val lexSim = cosineSimilarity(vectors[idA].orEmpty(), vectors[idB].orEmpty())
                val denseSim = OfflineSemanticEmbedder.cosine(
                    denseVectors[idA] ?: FloatArray(0),
                    denseVectors[idB] ?: FloatArray(0),
                ).coerceAtLeast(0f)
                val sim = (0.55f * denseSim + 0.45f * lexSim).coerceIn(0f, 1f)
                if (sim >= 0.28f) {
                    candidateNeighbors.getOrPut(idA) { mutableListOf() }.add(idB to sim)
                    candidateNeighbors.getOrPut(idB) { mutableListOf() }.add(idA to sim)
                }
            }
        }
        val keptSemanticPairs = HashSet<String>()
        candidateNeighbors.forEach { (idA, neighbors) ->
            neighbors.sortedByDescending { it.second }.take(3).forEach { (idB, sim) ->
                val pairKey = if (idA < idB) "$idA|$idB" else "$idB|$idA"
                if (keptSemanticPairs.add(pairKey)) {
                    edges += KnowledgeEdge(
                        fromId = "page:$idA",
                        toId = "page:$idB",
                        kind = GraphEdgeKind.SEMANTIC,
                        weight = sim.coerceIn(0.28f, 1f),
                        relationLabel = "SEMANTIC ${(sim * 100).toInt()}%",
                    )
                }
            }
        }

        // Merge persisted SQLite KRG nodes + typed semantic triples (optionally across Whole Library!)
        val pageIdSet = pageNodes.map { it.second.pageId }.toSet()
        val existingNodeIds = nodes.map { it.id }.toMutableSet()
        persistedNodes.forEach { kn ->
            if (kn.isDeleted || kn.id in existingNodeIds) return@forEach
            if (!includeGlobalLibrary && kn.sourcePageId.isNotBlank() && kn.sourcePageId !in pageIdSet) return@forEach
            val mappedKind = when (kn.type) {
                KrgNodeType.CONCEPT, KrgNodeType.ENTITY -> GraphNodeKind.CONCEPT
                KrgNodeType.FORMULA -> GraphNodeKind.FORMULA
                KrgNodeType.TAG -> GraphNodeKind.TAG
                KrgNodeType.NOTE -> if (includeGlobalLibrary) GraphNodeKind.PAGE else return@forEach
            }
            val srcPageIdx = pageNodes.firstOrNull { it.second.pageId == kn.sourcePageId }?.first
            nodes += KnowledgeNode(
                id = kn.id,
                label = kn.label.take(22),
                kind = mappedKind,
                pageIndex = srcPageIdx,
                pageId = kn.sourcePageId.takeIf { it.isNotBlank() },
                preview = kn.summary,
                latexEquations = if (kn.type == KrgNodeType.FORMULA) kn.summary else "",
                masteryScore = kn.masteryScore,
                reviewCount = kn.reviewCount,
                sourceNotebookId = kn.sourceNoteId,
            )
            existingNodeIds += kn.id
        }

        // In Whole Library mode, also add cross-notebook dense semantic bridges between concept/page nodes
        if (includeGlobalLibrary) {
            val crossCandidates = nodes.filter { it.kind == GraphNodeKind.PAGE || it.kind == GraphNodeKind.CONCEPT }.take(45)
            val crossVecs = crossCandidates.associate { it.id to OfflineSemanticEmbedder.embed("${it.label} ${it.preview} ${it.latexEquations}") }
            val existingPairs = edges.map { if (it.fromId < it.toId) "${it.fromId}|${it.toId}" else "${it.toId}|${it.fromId}" }.toMutableSet()
            for (i in crossCandidates.indices) {
                for (j in (i + 1) until crossCandidates.size) {
                    val a = crossCandidates[i]
                    val b = crossCandidates[j]
                    if (a.sourceNotebookId.isNotBlank() && a.sourceNotebookId == b.sourceNotebookId) continue
                    val pairKey = if (a.id < b.id) "${a.id}|${b.id}" else "${b.id}|${a.id}"
                    if (pairKey in existingPairs) continue
                    val sim = OfflineSemanticEmbedder.cosine(crossVecs[a.id] ?: FloatArray(0), crossVecs[b.id] ?: FloatArray(0))
                    if (sim >= 0.42f) {
                        existingPairs += pairKey
                        edges += KnowledgeEdge(
                            fromId = a.id,
                            toId = b.id,
                            kind = GraphEdgeKind.SEMANTIC,
                            weight = sim.coerceIn(0.42f, 1f),
                            relationLabel = "CROSS-NOTE ${(sim * 100).toInt()}%",
                        )
                    }
                }
            }
        }
        val existingEdgeKeys = edges.map { "${it.fromId}->${it.toId}:${it.kind}" }.toMutableSet()
        persistedEdges.forEach { ke ->
            if (ke.isDeleted) return@forEach
            if (ke.sourceNodeId !in existingNodeIds || ke.targetNodeId !in existingNodeIds) return@forEach
            val edgeKind = when (ke.relationType) {
                KrgRelationType.MENTIONED_IN -> GraphEdgeKind.SHARED_TAG
                KrgRelationType.RELATES_TO -> GraphEdgeKind.BACKLINK
                else -> GraphEdgeKind.CONCEPT_TRIPLE
            }
            val key = "${ke.sourceNodeId}->${ke.targetNodeId}:$edgeKind"
            if (existingEdgeKeys.add(key)) {
                edges += KnowledgeEdge(
                    fromId = ke.sourceNodeId,
                    toId = ke.targetNodeId,
                    kind = edgeKind,
                    weight = ke.weight.coerceIn(0.3f, 1.0f),
                    relationLabel = ke.relationType.name.replace('_', ' '),
                    evidenceSnippet = ke.evidenceSnippet,
                )
            }
        }

        // Analytics Pass: Degree + PageRank Importance + Label-Propagation Communities
        val degrees = HashMap<String, Int>(nodes.size)
        for (e in edges) {
            degrees[e.fromId] = (degrees[e.fromId] ?: 0) + 1
            degrees[e.toId] = (degrees[e.toId] ?: 0) + 1
        }
        val pageRanks = computePageRank(nodes, edges)
        val communities = detectCommunities(nodes, edges)

        val enrichedNodes = nodes.mapIndexed { idx, node ->
            node.copy(
                importance = pageRanks[idx],
                communityId = communities[idx],
                degree = degrees[node.id] ?: 0,
            )
        }

        val laidOut = computeForceLayout(enrichedNodes, edges)

        val topHubs = laidOut
            .sortedByDescending { it.importance }
            .take(5)
        val weakSpots = laidOut
            .filter { it.kind == GraphNodeKind.CONCEPT || it.kind == GraphNodeKind.FORMULA }
            .sortedWith(compareBy<KnowledgeNode> { it.masteryScore }.thenByDescending { it.importance })
            .take(6)
        val isolatedPages = laidOut
            .filter { it.kind == GraphNodeKind.PAGE && it.degree == 0 }
            .take(5)
        val communityCount = laidOut.map { it.communityId }.distinct().size

        return KnowledgeGraphData(
            nodes = laidOut,
            edges = edges,
            insights = GraphStudyInsights(
                topHubs = topHubs,
                weakSpots = weakSpots,
                isolatedPages = isolatedPages,
                communityCount = communityCount,
            ),
        )
    }

    /**
     * Fast undirected weighted PageRank (18 iterations) normalized to 0.0..1.0.
     */
    private fun computePageRank(nodes: List<KnowledgeNode>, edges: List<KnowledgeEdge>): FloatArray {
        val n = nodes.size
        if (n == 0) return FloatArray(0)
        val idxById = nodes.mapIndexed { i, node -> node.id to i }.toMap()
        val adj = Array(n) { ArrayList<Pair<Int, Float>>() }
        val weightSum = FloatArray(n)
        for (e in edges) {
            val u = idxById[e.fromId] ?: continue
            val v = idxById[e.toId] ?: continue
            if (u == v) continue
            val w = e.weight.coerceAtLeast(0.1f)
            adj[u].add(v to w)
            adj[v].add(u to w)
            weightSum[u] += w
            weightSum[v] += w
        }
        var rank = FloatArray(n) { 1f / n }
        var next = FloatArray(n)
        val damping = 0.85f
        val base = (1f - damping) / n
        repeat(18) {
            next.fill(base)
            for (u in 0 until n) {
                val sumW = weightSum[u]
                if (sumW <= 0f) continue
                val share = damping * rank[u] / sumW
                for ((v, w) in adj[u]) {
                    next[v] += share * w
                }
            }
            val tmp = rank
            rank = next
            next = tmp
        }
        val maxR = rank.maxOrNull() ?: 1f
        val minR = rank.minOrNull() ?: 0f
        val span = maxR - minR
        if (span < 1e-5f) return FloatArray(n) { 0.5f }
        return FloatArray(n) { i -> ((rank[i] - minR) / span).coerceIn(0f, 1f) }
    }

    /**
     * Fast Label-Propagation Community Detection (10 iterations) to cluster related topics.
     */
    private fun detectCommunities(nodes: List<KnowledgeNode>, edges: List<KnowledgeEdge>): IntArray {
        val n = nodes.size
        if (n == 0) return IntArray(0)
        val idxById = nodes.mapIndexed { i, node -> node.id to i }.toMap()
        val adj = Array(n) { ArrayList<Pair<Int, Float>>() }
        for (e in edges) {
            val u = idxById[e.fromId] ?: continue
            val v = idxById[e.toId] ?: continue
            if (u == v) continue
            val w = e.weight.coerceAtLeast(0.1f)
            adj[u].add(v to w)
            adj[v].add(u to w)
        }
        val labels = IntArray(n) { it }
        val votes = HashMap<Int, Float>(16)
        repeat(10) {
            var changed = false
            for (u in 0 until n) {
                if (adj[u].isEmpty()) continue
                votes.clear()
                for ((v, w) in adj[u]) {
                    val lbl = labels[v]
                    votes[lbl] = (votes[lbl] ?: 0f) + w
                }
                var bestLabel = labels[u]
                var bestWeight = -1f
                for ((lbl, w) in votes) {
                    if (w > bestWeight || (w == bestWeight && lbl < bestLabel)) {
                        bestWeight = w
                        bestLabel = lbl
                    }
                }
                if (bestLabel != labels[u]) {
                    labels[u] = bestLabel
                    changed = true
                }
            }
            if (!changed) return@repeat
        }
        // Compact community IDs to 0..K-1
        val remap = LinkedHashMap<Int, Int>()
        return IntArray(n) { i -> remap.getOrPut(labels[i]) { remap.size } }
    }

    private fun buildTermVector(text: String): Map<String, Float> {
        val cleaned = text.lowercase().replace(Regex("[^a-z0-9\\s]"), " ").trim()
        if (cleaned.isBlank()) return emptyMap()
        val counts = HashMap<String, Float>()
        val words = cleaned.split(Regex("\\s+")).filter { it.length >= 3 }
        for (w in words) {
            counts[w] = (counts[w] ?: 0f) + 2.0f
            if (w.length >= 4) {
                for (k in 0..(w.length - 3)) {
                    val tri = "3g_${w.substring(k, k + 3)}"
                    counts[tri] = (counts[tri] ?: 0f) + 0.5f
                }
            }
        }
        return counts
    }

    private fun cosineSimilarity(a: Map<String, Float>, b: Map<String, Float>): Float {
        if (a.isEmpty() || b.isEmpty()) return 0f
        var dot = 0f
        var normA = 0f
        var normB = 0f
        for ((k, v) in a) {
            normA += v * v
            b[k]?.let { dot += v * it }
        }
        for ((_, v) in b) normB += v * v
        val denom = sqrt(normA) * sqrt(normB)
        return if (denom <= 1e-6f) 0f else dot / denom
    }

    private fun computeForceLayout(
        nodes: List<KnowledgeNode>,
        edges: List<KnowledgeEdge>,
    ): List<KnowledgeNode> {
        if (nodes.isEmpty()) return emptyList()
        val n = nodes.size
        val radius = max(190f, n * 30f)
        val xs = FloatArray(n) { i ->
            val angle = (2.0 * PI * i / n.coerceAtLeast(1)).toFloat()
            cos(angle) * radius
        }
        val ys = FloatArray(n) { i ->
            val angle = (2.0 * PI * i / n.coerceAtLeast(1)).toFloat()
            sin(angle) * radius
        }
        val indexById = nodes.mapIndexed { idx, node -> node.id to idx }.toMap()
        val dx = FloatArray(n)
        val dy = FloatArray(n)
        val k = 185f

        repeat(56) { iter ->
            dx.fill(0f)
            dy.fill(0f)
            for (i in 0 until n) {
                for (j in (i + 1) until n) {
                    val vx = xs[i] - xs[j]
                    val vy = ys[i] - ys[j]
                    val dist = sqrt(vx * vx + vy * vy).coerceAtLeast(14f)
                    // Slightly gentler repulsion within same topic cluster so clusters group cleanly
                    val sameCluster = nodes[i].communityId == nodes[j].communityId
                    val repMult = if (sameCluster) 0.85f else 1.15f
                    val force = ((k * k) / dist) * repMult
                    val fx = (vx / dist) * force
                    val fy = (vy / dist) * force
                    dx[i] += fx
                    dy[i] += fy
                    dx[j] -= fx
                    dy[j] -= fy
                }
            }
            for (e in edges) {
                val u = indexById[e.fromId] ?: continue
                val v = indexById[e.toId] ?: continue
                val vx = xs[u] - xs[v]
                val vy = ys[u] - ys[v]
                val dist = sqrt(vx * vx + vy * vy).coerceAtLeast(14f)
                val force = ((dist * dist) / k) * (0.45f + 0.55f * e.weight)
                val fx = (vx / dist) * force
                val fy = (vy / dist) * force
                dx[u] -= fx
                dy[u] -= fy
                dx[v] += fx
                dy[v] += fy
            }
            val temp = 30f * (1f - iter / 60f)
            for (i in 0 until n) {
                dx[i] -= xs[i] * 0.04f
                dy[i] -= ys[i] * 0.04f
                val stepLen = sqrt(dx[i] * dx[i] + dy[i] * dy[i]).coerceAtLeast(0.01f)
                val clamped = stepLen.coerceAtMost(temp)
                xs[i] += (dx[i] / stepLen) * clamped
                ys[i] += (dy[i] / stepLen) * clamped
            }
        }

        return nodes.mapIndexed { i, node ->
            val safeX = if (xs[i].isFinite()) xs[i] else 0f
            val safeY = if (ys[i].isFinite()) ys[i] else 0f
            node.copy(x = safeX, y = safeY)
        }
    }
}

package com.noteflow.m2

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

private val CLUSTER_RING_COLORS = listOf(
    Color(0xFF0A84FF),
    Color(0xFF30D158),
    Color(0xFFBF5AF2),
    Color(0xFFFF9F0A),
    Color(0xFF64D2FF),
    Color(0xFFFF375F),
)

@Composable
fun KnowledgeGraphOverlay(
    visible: Boolean,
    manifest: NotebookManifest,
    searchDb: SearchIndexDb,
    refreshNonce: Int,
    notebookId: String = "",
    onOpenFlashcards: () -> Unit = {},
    onRescanNotebook: () -> Unit = {},
    onJumpToPageIndex: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    if (!visible) return

    val scope = rememberCoroutineScope()
    val view = LocalView.current

    var graph by remember { mutableStateOf(KnowledgeGraphData(emptyList(), emptyList())) }
    var selectedNode by remember { mutableStateOf<KnowledgeNode?>(null) }
    var neighborhoodHops by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    var filterMode by remember { mutableStateOf("ALL") }
    var searchQuery by remember { mutableStateOf("") }
    var showInsightsPanel by remember { mutableStateOf(true) }
    var globalLibraryMode by remember { mutableStateOf(false) }
    var localRefresh by remember { mutableIntStateOf(0) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var canvasSize by remember { mutableStateOf(IntSize(1000, 700)) }

    LaunchedEffect(visible, refreshNonce, localRefresh, globalLibraryMode, manifest.pages.size) {
        val built = withContext(Dispatchers.Default) {
            val records = runCatching { searchDb.getAllPages() }.getOrDefault(emptyList())
            val krgNodes = runCatching { searchDb.krgStore.getActiveNodes() }.getOrDefault(emptyList())
            val krgEdges = runCatching { searchDb.krgStore.getActiveEdges() }.getOrDefault(emptyList())
            runCatching {
                KnowledgeGraphEngine.buildGraph(
                    manifest = manifest,
                    indexedRecords = records,
                    persistedNodes = krgNodes,
                    persistedEdges = krgEdges,
                    includeGlobalLibrary = globalLibraryMode,
                    currentNotebookId = notebookId,
                )
            }.getOrDefault(KnowledgeGraphData(emptyList(), emptyList()))
        }
        graph = built
        selectedNode?.let { prev ->
            selectedNode = built.nodes.firstOrNull { it.id == prev.id }
        }
    }

    // Compute 2-hop neighborhood spotlight whenever a node is selected (via SQLite recursive CTE + in-memory edges)
    LaunchedEffect(selectedNode?.id, graph) {
        val sel = selectedNode
        if (sel == null) {
            neighborhoodHops = emptyMap()
        } else {
            neighborhoodHops = withContext(Dispatchers.Default) {
                val sqlHops = runCatching {
                    searchDb.krgStore.findKHopNeighborhood(sel.id, maxHops = 2)
                }.getOrDefault(emptyMap())
                val merged = LinkedHashMap<String, Int>(sqlHops)
                merged[sel.id] = 0
                // Also include in-memory semantic/backlink edges (1-hop + 2-hop)
                val adj = HashMap<String, MutableList<String>>()
                graph.edges.forEach { e ->
                    adj.getOrPut(e.fromId) { mutableListOf() }.add(e.toId)
                    adj.getOrPut(e.toId) { mutableListOf() }.add(e.fromId)
                }
                val hop1 = adj[sel.id].orEmpty()
                hop1.forEach { n1 ->
                    if ((merged[n1] ?: Int.MAX_VALUE) > 1) merged[n1] = 1
                    adj[n1].orEmpty().forEach { n2 ->
                        if ((merged[n2] ?: Int.MAX_VALUE) > 2) merged[n2] = 2
                    }
                }
                merged
            }
        }
    }

    val normalizedQuery = searchQuery.trim().lowercase()
    val matchingNodeIds = remember(graph, normalizedQuery) {
        if (normalizedQuery.isEmpty()) emptySet()
        else graph.nodes.filter {
            it.label.lowercase().contains(normalizedQuery) ||
                it.preview.lowercase().contains(normalizedQuery) ||
                it.latexEquations.lowercase().contains(normalizedQuery) ||
                it.tags.any { t -> t.lowercase().contains(normalizedQuery) }
        }.map { it.id }.toSet()
    }

    val filteredEdges = remember(graph, filterMode) {
        when (filterMode) {
            "BACKLINK" -> graph.edges.filter { it.kind == GraphEdgeKind.BACKLINK }
            "TAG" -> graph.edges.filter { it.kind == GraphEdgeKind.SHARED_TAG }
            "SEMANTIC" -> graph.edges.filter { it.kind == GraphEdgeKind.SEMANTIC }
            "CONCEPT" -> graph.edges.filter { it.kind == GraphEdgeKind.CONCEPT_TRIPLE }
            else -> graph.edges
        }
    }

    fun focusOnNode(node: KnowledgeNode) {
        performIosTick(view)
        selectedNode = node
        pan = Offset(-node.x * zoom, -node.y * zoom)
    }

    Surface(
        color = IosColors.DarkBase,
        modifier = Modifier
            .fillMaxSize()
            .zIndex(30f),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
        ) {
            // Top iOS Frosted Graph Control Bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .iosFrostedPill(darkMode = true, cornerRadius = 20.dp, shadowElevation = 12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    Icon(Icons.Default.Hub, contentDescription = null, tint = IosColors.AccentGreenDark, modifier = Modifier.size(22.dp))
                    Column {
                        Text(
                            text = "Knowledge Graph",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                        )
                        Text(
                            text = "${graph.nodes.size} nodes • ${filteredEdges.size} links • ${graph.insights.communityCount} clusters",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = IosColors.DarkLabelSecondary,
                        )
                    }

                    IosVerticalHairline(darkMode = true)

                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search concepts, formulas...", fontSize = 12.sp) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        singleLine = true,
                        modifier = Modifier.width(210.dp),
                    )

                    listOf(
                        "ALL" to "All",
                        "CONCEPT" to "Concepts",
                        "BACKLINK" to "Backlinks",
                        "TAG" to "#Tags",
                        "SEMANTIC" to "Semantic",
                        "WEAK" to "Weak Spots",
                    ).forEach { (key, label) ->
                        FilterChip(
                            selected = filterMode == key,
                            onClick = {
                                performIosTick(view)
                                filterMode = key
                            },
                            label = { Text(label) },
                        )
                    }

                    FilterChip(
                        selected = globalLibraryMode,
                        onClick = {
                            performIosTick(view)
                            globalLibraryMode = !globalLibraryMode
                        },
                        label = { Text(if (globalLibraryMode) "Whole Library" else "This Notebook") },
                    )

                    FilterChip(
                        selected = false,
                        onClick = {
                            performIosTick(view)
                            onOpenFlashcards()
                        },
                        leadingIcon = { Icon(Icons.Default.School, contentDescription = null, modifier = Modifier.size(15.dp)) },
                        label = { Text("Flashcards") },
                    )

                    FilterChip(
                        selected = showInsightsPanel,
                        onClick = {
                            performIosTick(view)
                            showInsightsPanel = !showInsightsPanel
                        },
                        leadingIcon = { Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(15.dp)) },
                        label = { Text("Insights") },
                    )

                    IconButton(
                        onClick = {
                            performIosTick(view)
                            onRescanNotebook()
                            localRefresh++
                        },
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = "Re-scan Notebook & PDF Text", tint = Color(0xFF93C5FD))
                    }

                    IconButton(
                        onClick = {
                            performIosTick(view)
                            onDismiss()
                        },
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Close Graph", tint = Color.White)
                    }
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .onSizeChanged { canvasSize = it }
                    .pointerInput(Unit) {
                        detectTransformGestures { _, gesturePan, gestureZoom, _ ->
                            if (gestureZoom.isFinite() && gestureZoom > 0f) {
                                zoom = (zoom * gestureZoom).coerceIn(0.40f, 3.2f)
                            }
                            if (gesturePan.x.isFinite() && gesturePan.y.isFinite()) {
                                pan = Offset(
                                    x = (pan.x + gesturePan.x).coerceIn(-2400f, 2400f),
                                    y = (pan.y + gesturePan.y).coerceIn(-2400f, 2400f),
                                )
                            }
                        }
                    }
                    .pointerInput(graph, pan, zoom, canvasSize) {
                        detectTapGestures { tap ->
                            val cx = canvasSize.width / 2f + pan.x
                            val cy = canvasSize.height / 2f + pan.y
                            val hit = graph.nodes.minByOrNull { node ->
                                val sx = cx + node.x * zoom
                                val sy = cy + node.y * zoom
                                hypot(tap.x - sx, tap.y - sy)
                            }?.takeIf { node ->
                                val sx = cx + node.x * zoom
                                val sy = cy + node.y * zoom
                                hypot(tap.x - sx, tap.y - sy) <= 46f * zoom.coerceAtLeast(0.8f)
                            }
                            if (hit != null) performIosTick(view)
                            selectedNode = hit
                        }
                    },
            ) {
                val activePageId = manifest.pages.getOrNull(manifest.activePageIndex)?.id
                val labelPaint = remember {
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = android.graphics.Color.WHITE
                        textSize = 24f
                        textAlign = Paint.Align.CENTER
                    }
                }
                val edgeLabelPaint = remember {
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = android.graphics.Color.argb(200, 216, 180, 254)
                        textSize = 18f
                        textAlign = Paint.Align.CENTER
                    }
                }

                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cx = size.width / 2f + pan.x
                    val cy = size.height / 2f + pan.y
                    val nodeById = graph.nodes.associateBy { it.id }
                    val hasSpotlight = selectedNode != null && neighborhoodHops.isNotEmpty()
                    val hasSearch = normalizedQuery.isNotEmpty()

                    filteredEdges.forEach { edge ->
                        val a = nodeById[edge.fromId] ?: return@forEach
                        val b = nodeById[edge.toId] ?: return@forEach
                        val p1 = Offset(cx + a.x * zoom, cy + a.y * zoom)
                        val p2 = Offset(cx + b.x * zoom, cy + b.y * zoom)

                        val inSpotlight = !hasSpotlight ||
                            (edge.fromId in neighborhoodHops && edge.toId in neighborhoodHops)
                        val alphaScale = if (inSpotlight) 1f else 0.14f

                        val (baseEdgeColor, dash) = when (edge.kind) {
                            GraphEdgeKind.BACKLINK -> Color(0xFF30D158) to null
                            GraphEdgeKind.SHARED_TAG -> Color(0xFFFFD60A).copy(alpha = 0.72f) to PathEffect.dashPathEffect(floatArrayOf(8f, 8f))
                            GraphEdgeKind.SEMANTIC -> Color(0xFF64D2FF).copy(alpha = 0.65f) to PathEffect.dashPathEffect(floatArrayOf(16f, 10f))
                            GraphEdgeKind.CONCEPT_TRIPLE -> Color(0xFFBF5AF2).copy(alpha = 0.88f) to null
                        }
                        val edgeColor = baseEdgeColor.copy(alpha = baseEdgeColor.alpha * alphaScale)
                        drawLine(
                            color = edgeColor,
                            start = p1,
                            end = p2,
                            strokeWidth = (2.2f + edge.weight * 2.0f) * zoom.coerceIn(0.6f, 1.6f),
                            pathEffect = dash,
                        )

                        // Directed arrowhead + relation label on typed Concept Triples when zoomed in or spotlighted
                        if (edge.kind == GraphEdgeKind.CONCEPT_TRIPLE && inSpotlight && zoom >= 0.85f) {
                            val angle = atan2((p2.y - p1.y).toDouble(), (p2.x - p1.x).toDouble())
                            val mid = Offset((p1.x + p2.x) * 0.5f, (p1.y + p2.y) * 0.5f)
                            val arrowLen = 11f * zoom.coerceIn(0.75f, 1.3f)
                            val a1 = Offset(
                                (mid.x - arrowLen * cos(angle - 0.45)).toFloat(),
                                (mid.y - arrowLen * sin(angle - 0.45)).toFloat(),
                            )
                            val a2 = Offset(
                                (mid.x - arrowLen * cos(angle + 0.45)).toFloat(),
                                (mid.y - arrowLen * sin(angle + 0.45)).toFloat(),
                            )
                            drawLine(color = edgeColor, start = mid, end = a1, strokeWidth = 2.2f)
                            drawLine(color = edgeColor, start = mid, end = a2, strokeWidth = 2.2f)

                            if (edge.relationLabel.isNotBlank() && (zoom >= 1.15f || hasSpotlight)) {
                                drawContext.canvas.nativeCanvas.drawText(
                                    edge.relationLabel,
                                    mid.x,
                                    mid.y - 8f,
                                    edgeLabelPaint,
                                )
                            }
                        }
                    }

                    graph.nodes.forEach { node ->
                        val pos = Offset(cx + node.x * zoom, cy + node.y * zoom)
                        val isCurrent = node.pageId != null && node.pageId == activePageId
                        val isSelected = selectedNode?.id == node.id
                        val isWeakModeDim = filterMode == "WEAK" &&
                            ((node.kind != GraphNodeKind.CONCEPT && node.kind != GraphNodeKind.FORMULA) || node.masteryScore >= 0.70f)
                        val inSpotlight = !hasSpotlight || (node.id in neighborhoodHops)
                        val inSearch = !hasSearch || (node.id in matchingNodeIds)
                        val nodeAlpha = when {
                            isSelected -> 1f
                            !inSpotlight || !inSearch || isWeakModeDim -> 0.22f
                            else -> 1f
                        }

                        // PageRank-weighted radius: core hub concepts & pages naturally stand out
                        val prBoost = 1f + node.importance * 0.45f
                        val radius = when (node.kind) {
                            GraphNodeKind.PAGE -> if (isCurrent) 27f else 21f
                            GraphNodeKind.TAG -> 16f
                            GraphNodeKind.CONCEPT -> 19f
                            GraphNodeKind.FORMULA -> 18f
                        } * prBoost * zoom.coerceIn(0.65f, 1.8f)

                        val fillColor = when {
                            isCurrent -> IosColors.AccentGreenDark
                            node.kind == GraphNodeKind.CONCEPT -> Color(0xFFBF5AF2)
                            node.kind == GraphNodeKind.FORMULA -> Color(0xFF64D2FF)
                            node.kind == GraphNodeKind.TAG -> Color(0xFFFFD60A)
                            node.latexEquations.isNotBlank() -> Color(0xFF64D2FF)
                            else -> IosColors.AccentBlueDark
                        }.copy(alpha = nodeAlpha)

                        // Cluster accent halo
                        val clusterColor = CLUSTER_RING_COLORS[node.communityId % CLUSTER_RING_COLORS.size]
                        if (isSelected) {
                            drawCircle(
                                color = Color.White.copy(alpha = 0.26f),
                                radius = radius + 12f,
                                center = pos,
                            )
                        } else if (node.kind == GraphNodeKind.CONCEPT || node.kind == GraphNodeKind.FORMULA) {
                            // Mastery ring: green when mastered (>= 0.7), amber when needs review
                            val ringColor = if (node.masteryScore >= 0.70f) {
                                IosColors.AccentGreenDark.copy(alpha = 0.85f * nodeAlpha)
                            } else {
                                Color(0xFFFF9F0A).copy(alpha = 0.55f * nodeAlpha)
                            }
                            drawCircle(
                                color = ringColor,
                                radius = radius + 4.5f,
                                center = pos,
                                style = Stroke(width = 2.5f),
                            )
                        } else {
                            drawCircle(
                                color = clusterColor.copy(alpha = 0.30f * nodeAlpha),
                                radius = radius + 4f,
                                center = pos,
                                style = Stroke(width = 1.8f),
                            )
                        }

                        drawCircle(color = fillColor, radius = radius, center = pos)
                        labelPaint.alpha = (255 * nodeAlpha).toInt().coerceIn(45, 255)
                        drawContext.canvas.nativeCanvas.drawText(
                            node.label,
                            pos.x,
                            pos.y + radius + 26f,
                            labelPaint,
                        )
                    }
                }

                // Compact Legend Pill (Top-Start)
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(14.dp)
                        .iosFrostedPill(darkMode = true, cornerRadius = 14.dp, shadowElevation = 8.dp),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    ) {
                        Text("● Active", color = IosColors.AccentGreenDark, style = MaterialTheme.typography.labelSmall)
                        Text("● Formula", color = Color(0xFF64D2FF), style = MaterialTheme.typography.labelSmall)
                        Text("● #Tag", color = Color(0xFFFFD60A), style = MaterialTheme.typography.labelSmall)
                        Text("● Concept", color = Color(0xFFBF5AF2), style = MaterialTheme.typography.labelSmall)
                    }
                }

                // Collapsible Study Insights Panel (Top-End): Top Hubs, Weak Spots, Isolated Pages
                if (showInsightsPanel) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(14.dp)
                            .width(268.dp)
                            .heightIn(max = 390.dp)
                            .iosFrostedPill(darkMode = true, cornerRadius = 20.dp, shadowElevation = 14.dp),
                    ) {
                        Column(
                            modifier = Modifier
                                .verticalScroll(rememberScrollState())
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = "Study Insights",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                            )

                            if (graph.insights.topHubs.isNotEmpty()) {
                                Text("CORE HUBS (PAGERANK)", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = IosColors.DarkLabelSecondary)
                                graph.insights.topHubs.forEach { hub ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(SquircleShape(10.dp))
                                            .background(IosColors.DarkNested)
                                            .clickable { focusOnNode(hub) }
                                            .padding(horizontal = 10.dp, vertical = 7.dp),
                                    ) {
                                        Text(
                                            text = hub.label,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Text(
                                            text = "${(hub.importance * 100).toInt()}%",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                            color = IosColors.AccentBlueDark,
                                        )
                                    }
                                }
                            }

                            if (graph.insights.weakSpots.isNotEmpty()) {
                                IosHorizontalHairline(darkMode = true, modifier = Modifier.fillMaxWidth())
                                Text("NEEDS REVIEW (ACTIVE RECALL)", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFFF9F0A))
                                graph.insights.weakSpots.forEach { weak ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(SquircleShape(10.dp))
                                            .background(IosColors.DarkNested)
                                            .clickable { focusOnNode(weak) }
                                            .padding(horizontal = 10.dp, vertical = 7.dp),
                                    ) {
                                        Text(
                                            text = weak.label,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Text(
                                            text = "${(weak.masteryScore * 100).toInt()}%",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                            color = if (weak.masteryScore >= 0.7f) IosColors.AccentGreenDark else Color(0xFFFF9F0A),
                                        )
                                    }
                                }
                            }

                            if (graph.insights.isolatedPages.isNotEmpty()) {
                                IosHorizontalHairline(darkMode = true, modifier = Modifier.fillMaxWidth())
                                Text("UNLINKED PAGES", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = IosColors.DarkLabelSecondary)
                                graph.insights.isolatedPages.forEach { iso ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(SquircleShape(10.dp))
                                            .background(IosColors.DarkNested)
                                            .clickable { focusOnNode(iso) }
                                            .padding(horizontal = 10.dp, vertical = 7.dp),
                                    ) {
                                        Text(
                                            text = iso.label,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = IosColors.DarkLabelSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Selected Node Frosted Inspector + Active Recall Controls + 1-Hop Neighbor Jump Chips
                selectedNode?.let { node ->
                    val neighborNodes = remember(node.id, graph) {
                        val neighborIds = graph.edges.mapNotNull { e ->
                            when {
                                e.fromId == node.id -> e.toId
                                e.toId == node.id -> e.fromId
                                else -> null
                            }
                        }.distinct()
                        val byId = graph.nodes.associateBy { it.id }
                        neighborIds.mapNotNull { byId[it] }.take(8)
                    }

                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(16.dp)
                            .fillMaxWidth(0.78f)
                            .iosFrostedPill(darkMode = true, cornerRadius = 22.dp, shadowElevation = 18.dp),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Text(
                                            text = node.label,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color.White,
                                        )
                                        Box(
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(IosColors.DarkNested)
                                                .padding(horizontal = 8.dp, vertical = 2.dp),
                                        ) {
                                            Text(
                                                text = "${node.kind.name} • Rank ${(node.importance * 100).toInt()}%",
                                                fontSize = 10.sp,
                                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                                color = IosColors.AccentBlueDark,
                                            )
                                        }
                                    }
                                    if (node.preview.isNotBlank()) {
                                        Text(
                                            text = node.preview.take(180),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color(0xFFD1D1D6),
                                        )
                                    }
                                    if (node.latexEquations.isNotBlank()) {
                                        Text(
                                            text = "LaTeX: ${node.latexEquations.take(100)}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                            color = Color(0xFF64D2FF),
                                        )
                                    }
                                }

                                // Active Recall Mastery Buttons for Concepts & Formulas
                                if (node.kind == GraphNodeKind.CONCEPT || node.kind == GraphNodeKind.FORMULA) {
                                    OutlinedButton(
                                        onClick = {
                                            performIosTick(view)
                                            scope.launch {
                                                searchDb.krgStore.recordNodeReview(node.id, remembered = false)
                                                localRefresh++
                                            }
                                        },
                                    ) {
                                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Again")
                                    }
                                    Button(
                                        onClick = {
                                            performIosConfirm(view)
                                            scope.launch {
                                                searchDb.krgStore.recordNodeReview(node.id, remembered = true)
                                                localRefresh++
                                            }
                                        },
                                    ) {
                                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Got It")
                                    }
                                }

                                if (node.pageIndex != null) {
                                    Button(
                                        onClick = {
                                            performIosConfirm(view)
                                            onJumpToPageIndex(node.pageIndex)
                                            onDismiss()
                                        },
                                    ) {
                                        Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Open Page")
                                    }
                                }
                            }

                            if (node.kind == GraphNodeKind.CONCEPT || node.kind == GraphNodeKind.FORMULA) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = "Mastery ${(node.masteryScore * 100).toInt()}% (${node.reviewCount} reviews)",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                        color = IosColors.DarkLabelSecondary,
                                    )
                                    LinearProgressIndicator(
                                        progress = { node.masteryScore.coerceIn(0f, 1f) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(5.dp)
                                            .clip(CircleShape),
                                        color = if (node.masteryScore >= 0.7f) IosColors.AccentGreenDark else Color(0xFFFF9F0A),
                                        trackColor = IosColors.DarkNested,
                                    )
                                }
                            }

                            // 1-Hop Connected Neighbor Chips (tap to traverse the graph!)
                            if (neighborNodes.isNotEmpty()) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                ) {
                                    neighborNodes.forEach { nb ->
                                        Box(
                                            modifier = Modifier
                                                .clip(SquircleShape(10.dp))
                                                .background(IosColors.DarkNested)
                                                .clickable { focusOnNode(nb) }
                                                .padding(horizontal = 10.dp, vertical = 5.dp),
                                        ) {
                                            Text(
                                                text = "→ ${nb.label}",
                                                fontSize = 11.sp,
                                                color = Color(0xFFE5E5EA),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

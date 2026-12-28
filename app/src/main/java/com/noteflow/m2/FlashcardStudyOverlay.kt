package com.noteflow.m2

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * v1.6.0 Dedicated FSRS Spaced-Repetition Flashcard & Stylus Scratchpad Study Mode.
 * Pulls FORMULA & CONCEPT nodes ordered by FSRS urgency, lets the student derive the formula
 * on a built-in low-latency stylus scratchpad before revealing the answer, and grades
 * Again / Hard / Good / Easy directly into SQLite mastery_score & review_count.
 */
@Composable
fun FlashcardStudyOverlay(
    visible: Boolean,
    notebookId: String,
    searchDb: SearchIndexDb,
    onReviewsUpdated: () -> Unit,
    onDismiss: () -> Unit,
) {
    if (!visible) return

    val scope = rememberCoroutineScope()
    val view = LocalView.current

    var globalLibraryScope by remember { mutableStateOf(true) }
    var cards by remember { mutableStateOf<List<KrgNodeRecord>>(emptyList()) }
    var currentIndex by remember { mutableIntStateOf(0) }
    var revealed by remember { mutableStateOf(false) }
    var completedInSession by remember { mutableIntStateOf(0) }
    var reloadNonce by remember { mutableIntStateOf(0) }

    // Scratchpad strokes (list of polylines in canvas px)
    var scratchStrokes by remember { mutableStateOf<List<List<Offset>>>(emptyList()) }
    var activeScratchStroke by remember { mutableStateOf<List<Offset>>(emptyList()) }

    LaunchedEffect(visible, globalLibraryScope, reloadNonce) {
        val loaded = withContext(Dispatchers.IO) {
            searchDb.krgStore.getFlashcardCandidates(
                notebookId = if (globalLibraryScope) null else notebookId,
                limit = 60,
            )
        }
        cards = loaded
        currentIndex = 0
        revealed = false
        scratchStrokes = emptyList()
        activeScratchStroke = emptyList()
    }

    val currentCard = cards.getOrNull(currentIndex)

    fun gradeCurrentCard(quality: Int) {
        val card = currentCard ?: return
        if (quality >= 2) performIosConfirm(view) else performIosTick(view)
        scope.launch {
            searchDb.krgStore.recordNodeReviewQuality(card.id, quality)
            onReviewsUpdated()
            completedInSession++
            revealed = false
            scratchStrokes = emptyList()
            activeScratchStroke = emptyList()
            if (currentIndex + 1 < cards.size) {
                currentIndex++
            } else {
                reloadNonce++
            }
        }
    }

    Surface(
        color = IosColors.DarkBase,
        modifier = Modifier
            .fillMaxSize()
            .zIndex(35f),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Top Frosted Study Header
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .iosFrostedPill(darkMode = true, cornerRadius = 20.dp, shadowElevation = 12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    Icon(
                        Icons.Default.School,
                        contentDescription = null,
                        tint = IosColors.AccentBlueDark,
                        modifier = Modifier.size(22.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "FSRS Flashcards & Scratchpad",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                        )
                        Text(
                            text = if (cards.isEmpty()) {
                                "Write #tags, formulas, or 'A is B' notes to auto-generate cards"
                            } else {
                                "Card ${currentIndex + 1} of ${cards.size} • Reviewed $completedInSession this session"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = IosColors.DarkLabelSecondary,
                        )
                    }

                    FilterChip(
                        selected = !globalLibraryScope,
                        onClick = {
                            performIosTick(view)
                            globalLibraryScope = false
                        },
                        label = { Text("This Notebook") },
                    )
                    FilterChip(
                        selected = globalLibraryScope,
                        onClick = {
                            performIosTick(view)
                            globalLibraryScope = true
                        },
                        label = { Text("Whole Library") },
                    )

                    IconButton(
                        onClick = {
                            performIosTick(view)
                            onDismiss()
                        },
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Close Flashcards", tint = Color.White)
                    }
                }
            }

            if (currentCard == null) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .iosFrostedPill(darkMode = true, cornerRadius = 22.dp, shadowElevation = 10.dp)
                        .padding(24.dp),
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "No Flashcards Ready Yet",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                        )
                        Text(
                            text = "Convert a formula with To Math, add [[Concept]] links, or write definitions like 'Slip is proportional to rotor resistance' in your notes — Student Notes automatically turns them into spaced-repetition flashcards.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = IosColors.DarkLabelSecondary,
                        )
                        OutlinedButton(onClick = onDismiss) {
                            Text("Back to Notes")
                        }
                    }
                }
            } else {
                // Prompt Card
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .iosFrostedPill(darkMode = true, cornerRadius = 20.dp, shadowElevation = 10.dp)
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            val badgeColor = when (currentCard.type) {
                                KrgNodeType.FORMULA -> Color(0xFF64D2FF)
                                KrgNodeType.CONCEPT -> Color(0xFFBF5AF2)
                                else -> IosColors.AccentGreenDark
                            }
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(badgeColor.copy(alpha = 0.22f))
                                    .padding(horizontal = 10.dp, vertical = 3.dp),
                            ) {
                                Text(
                                    text = currentCard.type.name,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = badgeColor,
                                )
                            }
                            Text(
                                text = "Mastery ${(currentCard.masteryScore * 100).toInt()}% • ${currentCard.reviewCount} reviews",
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = IosColors.DarkLabelSecondary,
                            )
                            Spacer(Modifier.weight(1f))
                            LinearProgressIndicator(
                                progress = { currentCard.masteryScore.coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .width(120.dp)
                                    .height(5.dp)
                                    .clip(CircleShape),
                                color = if (currentCard.masteryScore >= 0.7f) IosColors.AccentGreenDark else Color(0xFFFF9F0A),
                                trackColor = IosColors.DarkNested,
                            )
                        }
                        Text(
                            text = if (currentCard.type == KrgNodeType.FORMULA) {
                                "Derive / Recall Formula: ${currentCard.label}"
                            } else {
                                "Explain & Derive: ${currentCard.label}"
                            },
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                // Built-in Stylus Scratchpad Canvas
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clip(SquircleShape(20.dp))
                        .background(Color(0xFF141418))
                        .pointerInput(currentCard.id) {
                            awaitPointerEventScope {
                                while (true) {
                                    val ev = awaitPointerEvent(PointerEventPass.Main)
                                    val ch = ev.changes.firstOrNull() ?: continue
                                    if (!ch.previousPressed && ch.pressed) {
                                        activeScratchStroke = listOf(ch.position)
                                        ch.consume()
                                    } else if (ch.previousPressed && ch.pressed) {
                                        val pts = ArrayList<Offset>(activeScratchStroke.size + ch.historical.size + 1)
                                        pts.addAll(activeScratchStroke)
                                        ch.historical.forEach { pts.add(it.position) }
                                        pts.add(ch.position)
                                        activeScratchStroke = pts
                                        ch.consume()
                                    } else if (ch.previousPressed && !ch.pressed) {
                                        if (activeScratchStroke.isNotEmpty()) {
                                            scratchStrokes = scratchStrokes + listOf(activeScratchStroke)
                                            activeScratchStroke = emptyList()
                                        }
                                        ch.consume()
                                    }
                                }
                            }
                        },
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        // Subtle dot/line engineering grid
                        val step = 42f
                        var gx = step
                        while (gx < size.width) {
                            drawLine(Color.White.copy(alpha = 0.04f), Offset(gx, 0f), Offset(gx, size.height), strokeWidth = 1f)
                            gx += step
                        }
                        var gy = step
                        while (gy < size.height) {
                            drawLine(Color.White.copy(alpha = 0.04f), Offset(0f, gy), Offset(size.width, gy), strokeWidth = 1f)
                            gy += step
                        }

                        fun drawPolyline(pts: List<Offset>) {
                            if (pts.isEmpty()) return
                            if (pts.size == 1) {
                                drawCircle(Color(0xFF64D2FF), radius = 3.2f, center = pts[0])
                                return
                            }
                            val path = Path().apply {
                                moveTo(pts[0].x, pts[0].y)
                                for (i in 1 until pts.size) {
                                    val prev = pts[i - 1]
                                    val cur = pts[i]
                                    quadraticTo(prev.x, prev.y, (prev.x + cur.x) * 0.5f, (prev.y + cur.y) * 0.5f)
                                }
                                lineTo(pts.last().x, pts.last().y)
                            }
                            drawPath(
                                path = path,
                                color = Color(0xFF64D2FF),
                                style = Stroke(width = 5.2f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                            )
                        }

                        scratchStrokes.forEach { drawPolyline(it) }
                        drawPolyline(activeScratchStroke)
                    }

                    Text(
                        text = "Stylus Scratchpad — sketch your derivation before revealing",
                        style = MaterialTheme.typography.labelSmall,
                        color = IosColors.DarkLabelSecondary.copy(alpha = 0.7f),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(12.dp),
                    )

                    OutlinedButton(
                        onClick = {
                            performIosTick(view)
                            scratchStrokes = emptyList()
                            activeScratchStroke = emptyList()
                        },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(10.dp),
                    ) {
                        Icon(Icons.Default.CleaningServices, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Clear Pad")
                    }
                }

                // Answer Reveal & FSRS 4-Level Grading Bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .iosFrostedPill(darkMode = true, cornerRadius = 20.dp, shadowElevation = 14.dp)
                        .padding(16.dp),
                ) {
                    if (!revealed) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Button(
                                onClick = {
                                    performIosTick(view)
                                    revealed = true
                                },
                                modifier = Modifier.fillMaxWidth(0.55f),
                            ) {
                                Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Reveal Answer", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    } else {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState()),
                        ) {
                            Text(
                                text = "ANSWER FROM YOUR NOTES",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = IosColors.AccentGreenDark,
                            )
                            Text(
                                text = currentCard.summary.ifBlank { currentCard.label },
                                style = if (currentCard.type == KrgNodeType.FORMULA) {
                                    MaterialTheme.typography.bodyLarge.copy(fontFamily = FontFamily.Monospace)
                                } else {
                                    MaterialTheme.typography.bodyLarge
                                },
                                color = Color.White,
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Button(
                                    onClick = { gradeCurrentCard(0) },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF453A)),
                                    modifier = Modifier.weight(1f),
                                ) { Text("Again", color = Color.White) }
                                Button(
                                    onClick = { gradeCurrentCard(1) },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF9F0A)),
                                    modifier = Modifier.weight(1f),
                                ) { Text("Hard", color = Color.Black) }
                                Button(
                                    onClick = { gradeCurrentCard(2) },
                                    colors = ButtonDefaults.buttonColors(containerColor = IosColors.AccentBlueDark),
                                    modifier = Modifier.weight(1f),
                                ) { Text("Good", color = Color.White) }
                                Button(
                                    onClick = { gradeCurrentCard(3) },
                                    colors = ButtonDefaults.buttonColors(containerColor = IosColors.AccentGreenDark),
                                    modifier = Modifier.weight(1f),
                                ) { Text("Easy", color = Color.Black) }
                            }
                        }
                    }
                }
            }
        }
    }
}

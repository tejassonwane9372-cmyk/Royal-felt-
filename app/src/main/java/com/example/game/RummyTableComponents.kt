package com.example.game

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.StatusPill
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.ChampagneGoldBright
import com.example.ui.theme.ChampagneGoldDim
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.FeltBorder
import com.example.ui.theme.FeltSurface
import com.example.ui.theme.FeltSurfaceElevated
import com.example.ui.theme.IvoryText
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.MutedSage
import com.example.ui.theme.PlayingCardIvory
import com.example.ui.theme.PlayingCardShadow
import com.example.ui.theme.RoyalRuby
import com.example.ui.theme.RubyContainer
import com.example.ui.theme.SuitBlack
import com.example.ui.theme.SuitRed
import com.example.ui.theme.TableEmerald
import com.example.ui.theme.VoidObsidian

private val PrintedJokerDark = Color(0xFF23173A)
private val PrintedJokerMid = Color(0xFF3E2661)
private val WildTintIvory = Color(0xFFFCF3D9)

@Composable
fun RummyCardTile(
    card: PlayingCard?,
    isWildJoker: Boolean = false,
    selected: Boolean = false,
    faceDown: Boolean = false,
    highlighted: Boolean = false,
    cardWidth: Dp = 52.dp,
    cardHeight: Dp = 76.dp,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val liftY by animateDpAsState(
        targetValue = if (selected) (-10).dp else 0.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "rummyCardLift"
    )
    val scale by animateFloatAsState(
        targetValue = if (selected) 1.07f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "rummyCardScale"
    )
    val tiltY by animateFloatAsState(
        targetValue = if (selected) 6f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "rummyCardTilt"
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            selected -> ChampagneGoldBright
            highlighted -> TableEmerald
            card?.isPrintedJoker == true -> ChampagneGold
            isWildJoker -> ChampagneGold.copy(alpha = 0.85f)
            faceDown -> ChampagneGoldDim
            else -> Color(0xFFD5CCB8)
        },
        label = "rummyCardBorder"
    )
    val shape = RoundedCornerShape(8.dp)
    val cardDesc = when {
        faceDown || card == null -> "Face-down playing card"
        card.isPrintedJoker -> "Printed Joker${if (selected) ", selected" else ""}"
        else -> "${card.rankLabel} of ${card.suit.label}${if (isWildJoker) ", wild joker" else ""}${if (selected) ", selected" else ""}"
    }

    Box(
        modifier = modifier
            .offset(y = liftY)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                rotationY = tiltY
                cameraDistance = 12f * density
            }
            .then(if (onClick != null) Modifier.minimumInteractiveComponentSize() else Modifier)
            .width(cardWidth)
            .height(cardHeight)
            .shadow(if (selected) 10.dp else 3.dp, shape, ambientColor = PlayingCardShadow)
            .clip(shape)
            .then(
                when {
                    faceDown || card == null -> Modifier.background(
                        Brush.linearGradient(listOf(Color(0xFF153B2D), Color(0xFF0A1D16)))
                    )
                    card.isPrintedJoker -> Modifier.background(
                        Brush.linearGradient(listOf(PrintedJokerMid, PrintedJokerDark))
                    )
                    isWildJoker -> Modifier.background(WildTintIvory)
                    else -> Modifier.background(PlayingCardIvory)
                }
            )
            .border(if (selected || highlighted) 2.dp else 1.dp, borderColor, shape)
            .semantics { contentDescription = cardDesc }
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(4.dp)
    ) {
        when {
            faceDown || card == null -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .border(1.dp, ChampagneGold.copy(alpha = 0.45f), RoundedCornerShape(5.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "♠",
                        color = ChampagneGold.copy(alpha = 0.78f),
                        fontSize = (cardWidth.value * 0.36f).sp
                    )
                }
            }
            card.isPrintedJoker -> {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "JKR",
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = ChampagneGoldBright,
                        modifier = Modifier.align(Alignment.Start)
                    )
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        tint = ChampagneGoldBright,
                        modifier = Modifier.size((cardWidth.value * 0.4f).dp)
                    )
                    Text(
                        text = "0 PT",
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 8.sp,
                        color = ChampagneGold
                    )
                }
            }
            else -> {
                val ink = if (card.suit.isRed) SuitRed else SuitBlack
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${card.rankLabel}${card.suit.symbol}",
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = ink,
                            lineHeight = 11.sp
                        )
                        if (isWildJoker) {
                            Box(
                                modifier = Modifier
                                    .size(13.dp)
                                    .clip(CircleShape)
                                    .background(ChampagneGold),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "W",
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 8.sp,
                                    color = VoidObsidian,
                                    lineHeight = 8.sp
                                )
                            }
                        }
                    }
                    Text(
                        text = card.suit.symbol,
                        fontSize = (cardWidth.value * 0.36f).sp,
                        color = ink,
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isWildJoker) {
                            Icon(
                                imageVector = Icons.Filled.Star,
                                contentDescription = null,
                                tint = ChampagneGoldDim,
                                modifier = Modifier.size(10.dp)
                            )
                        } else {
                            Spacer(Modifier.width(1.dp))
                        }
                        Text(
                            text = card.rankLabel,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.sp,
                            color = ink
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun RummyDeckRow(
    state: RummyGameState,
    onDrawClosed: () -> Unit,
    onDrawOpen: () -> Unit,
    modifier: Modifier = Modifier
) {
    val canDraw = state.phase == RummyPhase.PLAYER_DRAW
    val openTop = state.topDiscardCard
    val isOpenLocked = openTop?.isPrintedJoker == true

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.Top
    ) {
        // Cut Wild Joker Indicator
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.width(72.dp)
        ) {
            Text(
                text = "WILD",
                style = MaterialTheme.typography.labelSmall,
                color = ChampagneGoldBright,
                fontWeight = FontWeight.Bold
            )
            if (state.wildJokerCard != null) {
                RummyCardTile(
                    card = state.wildJokerCard,
                    isWildJoker = true,
                    cardWidth = 54.dp,
                    cardHeight = 76.dp
                )
                Text(
                    text = "Cut: ${state.wildJokerCard.rankLabel}",
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 10.sp,
                    color = ChampagneGold,
                    maxLines = 1
                )
            } else {
                RummyCardTile(card = null, faceDown = true, cardWidth = 54.dp, cardHeight = 76.dp)
                Text(text = "Pending", style = MaterialTheme.typography.labelSmall, color = MutedSage)
            }
        }

        // Closed Deck
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.width(78.dp)
        ) {
            Text(
                text = "CLOSED (${state.closedDeck.size})",
                style = MaterialTheme.typography.labelSmall,
                color = if (canDraw) TableEmerald else MutedSage,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            RummyCardTile(
                card = null,
                faceDown = true,
                highlighted = canDraw,
                cardWidth = 56.dp,
                cardHeight = 78.dp,
                onClick = if (canDraw) onDrawClosed else null,
                modifier = Modifier.testTag("rummy_closed_deck")
            )
            if (state.reshuffleCount > 0) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "Deck reshuffled",
                        tint = ChampagneGold,
                        modifier = Modifier.size(11.dp)
                    )
                    Text(
                        text = "x${state.reshuffleCount}",
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 10.sp,
                        color = ChampagneGold
                    )
                }
            } else {
                Text(
                    text = if (canDraw) "Tap Draw" else "Waiting",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (canDraw) TableEmerald else MutedSage
                )
            }
        }

        // Open Discard Pile
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.width(78.dp)
        ) {
            Text(
                text = "OPEN (${state.openDiscardPile.size})",
                style = MaterialTheme.typography.labelSmall,
                color = if (state.canPickDiscard) TableEmerald else MutedSage,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            RummyCardTile(
                card = openTop,
                isWildJoker = openTop != null && RummyEngine.isWildJoker(openTop, state.wildJokerRank),
                faceDown = openTop == null,
                highlighted = state.canPickDiscard,
                cardWidth = 56.dp,
                cardHeight = 78.dp,
                onClick = if (canDraw) onDrawOpen else null,
                modifier = Modifier.testTag("rummy_open_pile")
            )
            if (isOpenLocked) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = "Printed joker locked",
                        tint = AmberWarn,
                        modifier = Modifier.size(11.dp)
                    )
                    Text(
                        text = "Locked",
                        style = MaterialTheme.typography.labelSmall,
                        color = AmberWarn
                    )
                }
            } else {
                Text(
                    text = if (state.canPickDiscard) "Tap Pick" else "Discard",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (state.canPickDiscard) TableEmerald else MutedSage
                )
            }
        }

        // Finish Slot
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.width(72.dp)
        ) {
            Text(
                text = "FINISH",
                style = MaterialTheme.typography.labelSmall,
                color = if (state.finishCard != null) ChampagneGoldBright else MutedSage,
                fontWeight = FontWeight.Bold
            )
            if (state.finishCard != null) {
                RummyCardTile(
                    card = state.finishCard,
                    isWildJoker = RummyEngine.isWildJoker(state.finishCard, state.wildJokerRank),
                    highlighted = state.lastResult == "WIN",
                    cardWidth = 54.dp,
                    cardHeight = 76.dp
                )
                Text(
                    text = "Shown",
                    style = MaterialTheme.typography.labelSmall,
                    color = ChampagneGoldBright
                )
            } else {
                Box(
                    modifier = Modifier
                        .width(54.dp)
                        .height(76.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(FeltSurface.copy(alpha = 0.7f))
                        .border(1.dp, ChampagneGold.copy(alpha = 0.35f), RoundedCornerShape(8.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "SHOW\nSLOT",
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 9.sp,
                        color = MutedSage,
                        textAlign = TextAlign.Center,
                        lineHeight = 12.sp
                    )
                }
                Text(
                    text = "14th Card",
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedSage,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun MeldValidationChecklist(
    validation: DeclarationValidation,
    modifier: Modifier = Modifier
) {
    val hasPure = validation.pureSequenceCount >= 1
    val hasSecondSeq = validation.totalSequenceCount >= 2
    val noInvalid = validation.invalidGroupCount == 0
    val scoreColor = when {
        validation.deadwoodPoints == 0 -> TableEmerald
        validation.deadwoodPoints <= 40 -> AmberWarn
        else -> RoyalRuby
    }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ChecklistChip(label = "Pure Seq", ok = hasPure)
            ChecklistChip(label = "2nd Seq", ok = hasSecondSeq)
            ChecklistChip(label = "Valid", ok = noInvalid)
            StatusPill(
                text = "Sets: ${validation.setCount}",
                color = if (validation.setCount > 0) ChampagneGoldBright else MutedSage,
                containerColor = FeltSurfaceElevated
            )
            StatusPill(
                text = "${validation.deadwoodPoints} pts",
                color = scoreColor,
                containerColor = when {
                    validation.deadwoodPoints == 0 -> EmeraldContainer
                    validation.deadwoodPoints <= 40 -> AmberContainer
                    else -> RubyContainer
                }
            )
        }
        Text(
            text = validation.summary,
            style = MaterialTheme.typography.bodySmall,
            color = if (validation.isValid) TableEmerald else MutedSage,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ChecklistChip(label: String, ok: Boolean) {
    Surface(
        shape = RoundedCornerShape(50),
        color = if (ok) EmeraldContainer else FeltSurfaceElevated,
        border = BorderStroke(1.dp, if (ok) TableEmerald.copy(alpha = 0.55f) else FeltBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = if (ok) Icons.Filled.CheckCircle else Icons.Filled.Cancel,
                contentDescription = "$label ${if (ok) "met" else "not met"}",
                tint = if (ok) TableEmerald else MutedSage,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = if (ok) TableEmerald else MutedSage
            )
        }
    }
}

@Composable
fun MeldGroupTray(
    evaluation: EvaluatedMeld,
    wildJokerRank: Int,
    selectedIds: Set<String>,
    interactive: Boolean,
    onCardToggle: (String) -> Unit,
    onReorderCard: ((groupId: String, cardId: String, delta: Int) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val (badgeText, badgeFg, badgeBg, borderColor) = when (evaluation.kind) {
        MeldKind.PURE_SEQUENCE -> Quad("PURE SEQ", TableEmerald, EmeraldContainer, TableEmerald.copy(alpha = 0.55f))
        MeldKind.IMPURE_SEQUENCE -> Quad("IMPURE SEQ", ChampagneGoldBright, AmberContainer, ChampagneGold.copy(alpha = 0.5f))
        MeldKind.SET -> Quad("SET", ChampagneGoldBright, EmeraldContainer, ChampagneGold.copy(alpha = 0.45f))
        MeldKind.INVALID -> Quad(
            "INVALID • ${evaluation.points} pts",
            RoyalRuby,
            RubyContainer,
            RoyalRuby.copy(alpha = 0.45f)
        )
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = FeltSurfaceElevated.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusPill(text = badgeText, color = badgeFg, containerColor = badgeBg)
                Text(
                    text = "${evaluation.group.cards.size} cards • ${evaluation.reason}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedSage,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 8.dp)
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(top = 10.dp, bottom = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                evaluation.group.cards.forEach { card ->
                    val dragMod = if (interactive && onReorderCard != null) {
                        Modifier.pointerInput(evaluation.group.id, card.id) {
                            var accum = 0f
                            detectHorizontalDragGestures(
                                onDragEnd = { accum = 0f },
                                onHorizontalDrag = { change, dragAmount ->
                                    change.consume()
                                    accum += dragAmount
                                    if (accum > 48f) {
                                        onReorderCard(evaluation.group.id, card.id, 1)
                                        accum = 0f
                                    } else if (accum < -48f) {
                                        onReorderCard(evaluation.group.id, card.id, -1)
                                        accum = 0f
                                    }
                                }
                            )
                        }
                    } else Modifier

                    RummyCardTile(
                        card = card,
                        isWildJoker = RummyEngine.isWildJoker(card, wildJokerRank),
                        selected = selectedIds.contains(card.id),
                        cardWidth = 50.dp,
                        cardHeight = 72.dp,
                        onClick = if (interactive) { { onCardToggle(card.id) } } else null,
                        modifier = dragMod
                    )
                }
            }
        }
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

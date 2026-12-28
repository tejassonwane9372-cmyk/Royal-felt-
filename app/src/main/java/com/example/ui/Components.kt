package com.example.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.formatCurrency
import com.example.game.PappuSymbol
import com.example.game.PlayingCard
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

@Composable
fun FeltImage(
    resId: Int,
    contentDescription: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop
) {
    val previewPainter = if (LocalInspectionMode.current) painterResource(resId) else null
    AsyncImage(
        model = resId,
        contentDescription = contentDescription,
        placeholder = previewPainter,
        error = previewPainter,
        contentScale = contentScale,
        modifier = modifier
    )
}

@Composable
fun FeltCard(
    modifier: Modifier = Modifier,
    elevated: Boolean = false,
    accentBorder: Color? = null,
    content: @Composable () -> Unit
) {
    LiquidGlassPanel(
        modifier = modifier,
        elevated = elevated,
        cornerRadius = 18.dp,
        accentBorder = accentBorder,
        content = content
    )
}

@Composable
fun StatusPill(
    text: String,
    color: Color,
    containerColor: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(containerColor)
            .border(1.dp, color.copy(alpha = 0.4f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun SandboxNoticePill(modifier: Modifier = Modifier) {
    StatusPill(
        text = "VIRTUAL POINTS • 18+",
        color = AmberWarn,
        containerColor = AmberContainer,
        modifier = modifier
    )
}

@Composable
fun GoldPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(50.dp),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = ChampagneGold,
            contentColor = VoidObsidian,
            disabledContainerColor = FeltSurfaceElevated,
            disabledContentColor = MutedSage
        )
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun TopBalanceHeader(
    title: String,
    subtitle: String,
    balanceCents: Long,
    isKycVerified: Boolean,
    onWalletClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val textColor = MaterialTheme.colorScheme.onBackground
    val subColor = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineLarge,
                    color = textColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (isKycVerified) {
                    Icon(
                        imageVector = Icons.Filled.VerifiedUser,
                        contentDescription = "Verified Player",
                        tint = TableEmerald,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = subColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(8.dp))
        Surface(
            onClick = onWalletClick,
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.surfaceVariant,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
            modifier = Modifier.height(48.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.AccountBalanceWallet,
                    contentDescription = "Points balance",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = balanceCents.formatCurrency(),
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
fun PlayingCardView(
    card: PlayingCard?,
    selected: Boolean = false,
    faceDown: Boolean = false,
    cardWidth: Dp = 56.dp,
    cardHeight: Dp = 80.dp,
    onClick: (() -> Unit)? = null
) {
    val liftY by animateDpAsState(
        targetValue = if (selected) (-12).dp else 0.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "cardLift"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) ChampagneGold else if (faceDown) ChampagneGoldDim else Color(0xFFD9D2C2),
        label = "cardBorder"
    )
    val shape = RoundedCornerShape(8.dp)
    Box(
        modifier = Modifier
            .offset(y = liftY)
            .width(cardWidth)
            .height(cardHeight)
            .shadow(if (selected) 8.dp else 3.dp, shape, ambientColor = PlayingCardShadow)
            .clip(shape)
            .then(
                if (faceDown || card == null) {
                    Modifier.background(
                        Brush.linearGradient(
                            listOf(Color(0xFF143528), Color(0xFF0A1E17))
                        )
                    )
                } else {
                    Modifier.background(PlayingCardIvory)
                }
            )
            .border(if (selected) 2.dp else 1.dp, borderColor, shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(5.dp)
    ) {
        if (faceDown || card == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .border(1.dp, ChampagneGold.copy(alpha = 0.45f), RoundedCornerShape(5.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "♠",
                    color = ChampagneGold.copy(alpha = 0.7f),
                    fontSize = 20.sp
                )
            }
        } else {
            val ink = if (card.suit.isRed) SuitRed else SuitBlack
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${card.rankLabel}${card.suit.symbol}",
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    color = ink,
                    lineHeight = 12.sp
                )
                Text(
                    text = card.suit.symbol,
                    fontSize = (cardWidth.value * 0.36f).sp,
                    color = ink,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )
                Text(
                    text = card.rankLabel,
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    color = ink,
                    modifier = Modifier.align(Alignment.End)
                )
            }
        }
    }
}

@Composable
fun PappuDieView(
    symbol: PappuSymbol,
    modifier: Modifier = Modifier,
    size: Dp = 54.dp
) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = modifier
            .size(size)
            .shadow(4.dp, shape)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFFFDF8EA), Color(0xFFE7D9B4))
                )
            )
            .border(2.dp, ChampagneGoldDim, shape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = symbol.glyph,
            fontSize = (size.value * 0.48f).sp,
            color = if (symbol.isRed) RoyalRuby else SuitBlack,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun StakeChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = if (selected) ChampagneGold else FeltSurfaceElevated,
        border = BorderStroke(1.dp, if (selected) ChampagneGoldBright else FeltBorder),
        modifier = modifier.height(48.dp)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                color = if (selected) VoidObsidian else IvoryText
            )
        }
    }
}

@Composable
fun MetricTile(
    label: String,
    value: String,
    accent: Color = ChampagneGoldBright,
    modifier: Modifier = Modifier
) {
    FeltCard(modifier = modifier, elevated = true) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MutedSage,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun KycStatusBadge(status: String, modifier: Modifier = Modifier) {
    val (label, fg, bg) = when (status) {
        "VERIFIED" -> Triple("KYC Verified", TableEmerald, EmeraldContainer)
        "PENDING" -> Triple("KYC Pending", AmberWarn, AmberContainer)
        "REJECTED" -> Triple("KYC Action Needed", RoyalRuby, RubyContainer)
        else -> Triple("KYC Unverified", MutedSage, FeltSurfaceElevated)
    }
    StatusPill(text = label, color = fg, containerColor = bg, modifier = modifier)
}

@Composable
fun PlayerAvatar(name: String, size: Dp = 40.dp, accent: Color = ChampagneGold) {
    val initial = name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "R"
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(accent.copy(alpha = 0.18f))
            .border(1.dp, accent.copy(alpha = 0.6f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = initial,
            style = MaterialTheme.typography.titleMedium,
            color = accent,
            fontWeight = FontWeight.Bold
        )
    }
}

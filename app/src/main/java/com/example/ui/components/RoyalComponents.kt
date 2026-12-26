package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import android.graphics.BitmapFactory
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.RoyalemateConfig
import com.example.ui.theme.AntiqueGold
import com.example.ui.theme.BurnishedGold
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.LiquidityCyan
import com.example.ui.theme.LiquidityDeep
import com.example.ui.theme.ObsidianNight
import com.example.ui.theme.RoyalVelvet
import com.example.ui.theme.SapphireCard
import com.example.ui.theme.SapphireElevated
import com.example.ui.theme.TextIvory
import com.example.ui.theme.TextSilver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val RoyalBackgroundBrush = Brush.verticalGradient(
    colors = listOf(
        Color(0xFF15244A),
        RoyalVelvet,
        ObsidianNight
    )
)

@Volatile
private var cachedEmblemBitmap: ImageBitmap? = null

@Composable
fun RoyalBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(RoyalBackgroundBrush),
        content = content
    )
}

@Composable
fun RoyalEmblem(
    size: Dp = 140.dp,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var emblem by remember { mutableStateOf(cachedEmblemBitmap) }

    LaunchedEffect(emblem == null) {
        if (emblem == null) {
            withFrameNanos { }
            withFrameNanos { }
            val loaded = withContext(Dispatchers.IO) {
                val options = BitmapFactory.Options().apply {
                    inPreferredConfig = android.graphics.Bitmap.Config.RGB_565
                }
                BitmapFactory.decodeResource(
                    context.applicationContext.resources,
                    R.drawable.royalemate_emblem,
                    options
                )?.asImageBitmap()
            }
            if (loaded != null) {
                cachedEmblemBitmap = loaded
                emblem = loaded
            }
        }
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .drawBehind {
                val baseRadius = this.size.maxDimension / 2f
                drawCircle(
                    color = BurnishedGold.copy(alpha = 0.08f),
                    radius = baseRadius * 1.24f
                )
                drawCircle(
                    color = BurnishedGold.copy(alpha = 0.14f),
                    radius = baseRadius * 1.12f
                )
            }
            .clip(CircleShape)
            .background(ObsidianNight)
            .border(
                width = 2.5.dp,
                brush = Brush.linearGradient(listOf(ChampagneGold, AntiqueGold, ChampagneGold)),
                shape = CircleShape
            )
    ) {
        val loaded = emblem
        if (loaded != null) {
            Image(
                bitmap = loaded,
                contentDescription = "Royalemate emblem",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
fun RoyalCard(
    modifier: Modifier = Modifier,
    borderColor: Color = BurnishedGold.copy(alpha = 0.28f),
    containerColor: Color = SapphireCard.copy(alpha = 0.92f),
    content: @Composable () -> Unit
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = 4.dp,
        content = content
    )
}

@Composable
fun GoldPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    testTag: String? = null
) {
    val taggedModifier = if (testTag != null) modifier.testTag(testTag) else modifier
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = taggedModifier.height(52.dp),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.Transparent,
            contentColor = ObsidianNight,
            disabledContainerColor = SapphireElevated,
            disabledContentColor = TextSilver.copy(alpha = 0.5f)
        ),
        contentPadding = PaddingValues(0.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    if (enabled) {
                        Brush.horizontalGradient(listOf(AntiqueGold, ChampagneGold, BurnishedGold))
                    } else {
                        Brush.horizontalGradient(listOf(SapphireElevated, SapphireElevated))
                    },
                    shape = RoundedCornerShape(14.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp
                )
            )
        }
    }
}

/**
 * Glowing Clash-Royale-inspired Liquidity bar showing exact current/10 orbs and numeric readout.
 */
@Composable
fun LiquidityBar(
    amount: Int,
    maxAmount: Int = RoyalemateConfig.MAX_LIQUIDITY,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .background(Color(0xFF0A162E), RoundedCornerShape(20.dp))
            .border(1.dp, LiquidityCyan.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
            .padding(horizontal = if (compact) 8.dp else 10.dp, vertical = if (compact) 4.dp else 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.WaterDrop,
            contentDescription = "Liquidity",
            tint = LiquidityCyan,
            modifier = Modifier.size(if (compact) 14.dp else 18.dp)
        )
        Text(
            text = "$amount/$maxAmount",
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = FontWeight.Bold,
                fontSize = if (compact) 12.sp else 14.sp,
                color = TextIvory
            )
        )
        if (!compact) {
            Spacer(Modifier.width(2.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                for (i in 1..maxAmount) {
                    val filled = i <= amount
                    val color by animateColorAsState(
                        targetValue = if (filled) LiquidityCyan else Color(0xFF1A2A48),
                        animationSpec = tween(220),
                        label = "liq_pip"
                    )
                    Box(
                        modifier = Modifier
                            .size(width = 7.dp, height = 11.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(
                                if (filled) Brush.verticalGradient(listOf(LiquidityCyan, LiquidityDeep))
                                else Brush.verticalGradient(listOf(color, color))
                            )
                    )
                }
            }
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            color = ChampagneGold
        )
        if (subtitle != null) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSilver
            )
        }
    }
}

package com.vanvault.android.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.vanvault.android.ui.theme.Dimens
import com.vanvault.android.ui.util.A11y.decorative

/**
 * Bloque de esqueleto con efecto shimmer (Material 3 — Item 11 y Item 02).
 * Puramente decorativo para TalkBack via [decorative].
 */
@Composable
fun SkeletonBox(
    modifier: Modifier = Modifier,
    shape: Shape = MaterialTheme.shapes.extraSmall,
    isLoading: Boolean = true
) {
    if (!isLoading) return

    val transition = rememberInfiniteTransition(label = "skeleton")
    val translateX by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1000f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer"
    )

    val baseColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val highlightColor = MaterialTheme.colorScheme.surfaceContainerHighest

    val brush = Brush.linearGradient(
        colors = listOf(baseColor, highlightColor, baseColor),
        start = Offset(translateX - 600f, 0f),
        end = Offset(translateX, 0f)
    )

    Box(
        modifier = modifier
            .clip(shape)
            .background(brush)
            .decorative()
    )
}

@Composable
fun SkeletonProductCard(
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Dimens.CardPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
        ) {
            SkeletonBox(
                modifier = Modifier
                    .fillMaxWidth(0.55f)
                    .height(16.dp)
            )
            SkeletonBox(
                modifier = Modifier
                    .fillMaxWidth(0.35f)
                    .height(12.dp)
            )
            Spacer(Modifier.height(Dimens.ItemGap))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(Dimens.MicroGap)) {
                    SkeletonBox(modifier = Modifier.width(72.dp).height(12.dp))
                    SkeletonBox(modifier = Modifier.width(96.dp).height(16.dp))
                }
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(Dimens.MicroGap)
                ) {
                    SkeletonBox(modifier = Modifier.width(64.dp).height(12.dp))
                    SkeletonBox(modifier = Modifier.width(96.dp).height(16.dp))
                }
            }
        }
    }
}

@Composable
fun SkeletonProductList(
    modifier: Modifier = Modifier,
    itemCount: Int = 5
) {
    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(Dimens.CardGap)
    ) {
        repeat(itemCount) {
            SkeletonProductCard()
        }
    }
}

@Composable
fun SkeletonSoldItem(modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(Dimens.CardPadding),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SkeletonBox(
                modifier = Modifier.size(Dimens.MinTouchTarget),
                shape = MaterialTheme.shapes.small
            )
            Spacer(Modifier.width(Dimens.CardGap))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
            ) {
                SkeletonBox(Modifier.fillMaxWidth(0.6f).height(16.dp))
                SkeletonBox(Modifier.fillMaxWidth(0.35f).height(12.dp))
            }
            Spacer(Modifier.width(Dimens.ItemGap))
            SkeletonBox(Modifier.width(88.dp).height(16.dp))
        }
    }
}

@Composable
fun SkeletonUserCard(modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(Dimens.CardGap),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SkeletonBox(
                modifier = Modifier.size(Dimens.AvatarMedium),
                shape = CircleShape
            )
            Spacer(Modifier.width(Dimens.CardGap))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
            ) {
                SkeletonBox(Modifier.fillMaxWidth(0.5f).height(16.dp))
                SkeletonBox(Modifier.fillMaxWidth(0.7f).height(12.dp))
            }
            Spacer(Modifier.width(Dimens.ItemGap))
            SkeletonBox(
                modifier = Modifier.width(72.dp).height(24.dp),
                shape = MaterialTheme.shapes.small
            )
        }
    }
}

@Composable
fun SkeletonMetricCard(modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(96.dp),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(Dimens.CardPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                SkeletonBox(Modifier.fillMaxWidth(0.5f).height(16.dp))
                SkeletonBox(
                    modifier = Modifier.size(Dimens.IconSize),
                    shape = CircleShape
                )
            }
            SkeletonBox(Modifier.fillMaxWidth(0.6f).height(24.dp))
        }
    }
}

@Composable
fun SkeletonProfileHeader(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = Dimens.SectionGap),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        SkeletonBox(
            modifier = Modifier.size(Dimens.AvatarLarge),
            shape = CircleShape
        )
        Spacer(Modifier.height(Dimens.CardGap))
        SkeletonBox(
            modifier = Modifier
                .width(184.dp)
                .height(24.dp)
        )
        Spacer(Modifier.height(Dimens.ItemGap))
        SkeletonBox(
            modifier = Modifier
                .width(224.dp)
                .height(16.dp)
        )
    }
}

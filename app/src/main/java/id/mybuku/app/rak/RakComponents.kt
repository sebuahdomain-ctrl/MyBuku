package id.mybuku.app.rak

import android.graphics.Bitmap
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

private val SoftEase = CubicBezierEasing(0.32f, 0.72f, 0f, 1f)

/** Fades and slides a card in, one after another. Only the first few items animate. */
@Composable
fun Modifier.staggerIn(index: Int): Modifier {
    if (index > 9) return this
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(index * 55L)
        progress.animateTo(1f, tween(550, easing = SoftEase))
    }
    return this.graphicsLayer {
        val p = progress.value
        alpha = p
        translationY = (1f - p) * 14.dp.toPx()
        val s = 0.98f + 0.02f * p
        scaleX = s
        scaleY = s
    }
}

/** Progress fraction (0..1) that grows from zero the first time it is shown. */
@Composable
fun animatedFraction(percent: Int): Float {
    var started by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(300)
        started = true
    }
    val fraction by animateFloatAsState(
        targetValue = if (started) percent.coerceIn(0, 100) / 100f else 0f,
        animationSpec = tween(900, easing = SoftEase),
        label = "progress",
    )
    return fraction
}

/** Cover with the book's own picture (or a plain color with a big letter), spine effect, and an optional thin progress bar. */
@Composable
fun BookCover(
    title: String,
    progressPercent: Int,
    showProgress: Boolean,
    letterSize: TextUnit,
    cornerRadius: Dp,
    modifier: Modifier = Modifier,
    cover: Bitmap? = null,
) {
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .shadow(8.dp, shape)
            .clip(shape)
            .background(coverColorFor(title)),
        contentAlignment = Alignment.Center,
    ) {
        if (cover != null) {
            val picture = remember(cover) { cover.asImageBitmap() }
            Image(
                bitmap = picture,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
            )
        } else {
            Text(
                text = coverLetter(title),
                color = CoverTextColor,
                fontFamily = RakSerif,
                fontWeight = FontWeight.Medium,
                fontSize = letterSize,
                style = TextStyle(shadow = Shadow(Color.Black.copy(alpha = 0.35f), Offset(0f, 2f), 3f)),
            )
        }
        Box(
            modifier = Modifier
                .matchParentSize()
                .drawWithCache {
                    val spine = Brush.horizontalGradient(
                        0f to Color.Black.copy(alpha = 0.30f),
                        0.04f to Color.White.copy(alpha = 0.16f),
                        0.08f to Color.Black.copy(alpha = 0.12f),
                        0.16f to Color.Transparent,
                    )
                    val sheen = Brush.linearGradient(
                        0f to Color.White.copy(alpha = 0.18f),
                        0.45f to Color.Transparent,
                        1f to Color.Black.copy(alpha = 0.20f),
                        start = Offset(0f, 0f),
                        end = Offset(size.width * 0.35f, size.height),
                    )
                    onDrawBehind {
                        drawRect(spine)
                        drawRect(sheen)
                    }
                },
        )
        if (showProgress) {
            val fraction = animatedFraction(progressPercent)
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(start = 8.dp, end = 8.dp, bottom = 8.dp)
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color.Black.copy(alpha = 0.35f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(fraction)
                        .background(CoverTextColor),
                )
            }
        }
    }
}

@Composable
fun MonoText(text: String, color: Color, modifier: Modifier = Modifier) {
    Text(
        text = text,
        color = color,
        fontFamily = RakMono,
        fontSize = 11.sp,
        modifier = modifier,
    )
}

@Composable
fun MonoTag(text: String) {
    val c = LocalRakColors.current
    Text(
        text = text,
        color = c.muted,
        fontFamily = RakMono,
        fontSize = 11.sp,
        modifier = Modifier
            .border(1.dp, c.muted, RoundedCornerShape(3.dp))
            .padding(horizontal = 5.dp, vertical = 1.dp),
    )
}

/** The three-dot button that opens the status menu. */
@Composable
fun DotsButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalRakColors.current
    Box(
        modifier = modifier
            .requiredSize(44.dp)
            .clip(CircleShape)
            .semantics { contentDescription = "Ubah status" }
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        RakIconView(RakIcon.DOTS, c.text)
    }
}

@Composable
fun PillButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalRakColors.current
    Box(
        modifier = modifier
            .heightIn(min = 44.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(c.buttonBg)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 22.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = text, color = c.buttonText, fontSize = 14.sp)
    }
}

@Composable
fun CountLine(text: String) {
    val c = LocalRakColors.current
    Text(
        text = text,
        color = c.muted,
        fontSize = 12.sp,
        letterSpacing = 0.24.sp,
    )
}

/** A book in the two-column grid. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BookCard(
    item: RakBookItem,
    onClick: () -> Unit,
    onMenu: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalRakColors.current
    val title = item.book.rakTitle()
    val missing = item.book.isMissing
    val meta = rememberBookMeta(item.book)

    Column(modifier = modifier) {
        BookCover(
            title = title,
            progressPercent = item.progressPercent,
            showProgress = item.progressPercent > 0 && !missing,
            letterSize = 44.sp,
            cornerRadius = 10.dp,
            cover = meta?.cover,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .graphicsLayer { alpha = if (missing) 0.45f else 1f }
                .clickable(onClick = onClick),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onClick),
            ) {
                Text(
                    text = title,
                    color = c.text,
                    fontFamily = RakSerif,
                    fontWeight = FontWeight.Medium,
                    fontSize = 16.sp,
                    lineHeight = 19.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val author = meta?.author
                if (author != null) {
                    AuthorLine(author, Modifier.padding(top = 3.dp))
                }
                FlowRow(
                    modifier = Modifier.padding(top = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    MonoTag(item.book.type.name)
                    if (missing) {
                        MonoText("File tidak ditemukan", c.error)
                    } else {
                        MonoText("${item.progressPercent}%", c.muted)
                        val last = item.lastReadAt
                        if (last != null) {
                            MonoText(relativeReadLabel(last), c.muted)
                        }
                    }
                }
            }
            Box(
                modifier = Modifier
                    .width(32.dp)
                    .height(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                DotsButton(onClick = onMenu)
            }
        }
    }
}

/** The "Lanjutkan" card at the top of the Semua tab. */
@Composable
fun HeroCard(
    item: RakBookItem,
    onContinue: () -> Unit,
    onMenu: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalRakColors.current
    val title = item.book.rakTitle()
    val shape = RoundedCornerShape(18.dp)
    val fraction = animatedFraction(item.progressPercent)
    val meta = rememberBookMeta(item.book)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .shadow(8.dp, shape)
            .clip(shape)
            .background(c.card)
            .background(
                Brush.verticalGradient(
                    0f to Color.White.copy(alpha = 0.16f),
                    0.55f to Color.Transparent,
                ),
            ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            BookCover(
                title = title,
                progressPercent = 0,
                showProgress = false,
                letterSize = 30.sp,
                cornerRadius = 6.dp,
                cover = meta?.cover,
                modifier = Modifier.size(width = 64.dp, height = 96.dp),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(modifier = Modifier.padding(end = 28.dp)) {
                    MonoText("LANJUTKAN", c.muted)
                    Text(
                        text = title,
                        color = c.text,
                        fontFamily = RakSerif,
                        fontWeight = FontWeight.Medium,
                        fontSize = 19.sp,
                        lineHeight = 23.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                    val author = meta?.author
                    if (author != null) {
                        AuthorLine(author, Modifier.padding(top = 4.dp))
                    } else {
                        val position = item.positionLabel
                        if (position != null) {
                            MonoText(position, c.muted, Modifier.padding(top = 4.dp))
                        }
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(c.bg),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(fraction)
                                .background(c.accent),
                        )
                    }
                    MonoText("${item.progressPercent}%", c.muted)
                }
                PillButton(
                    text = "Lanjut membaca",
                    onClick = onContinue,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        DotsButton(
            onClick = onMenu,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(2.dp),
        )
    }
}

/** A bookmark or highlight in the Ditandai tab. */
@Composable
fun MarkerRow(
    marker: RakMarkerItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalRakColors.current
    val title = marker.book.rakTitle()
    val shape = RoundedCornerShape(16.dp)
    val meta = rememberBookMeta(marker.book)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .shadow(3.dp, shape)
            .clip(shape)
            .background(c.card)
            .clickable(onClick = onClick)
            .padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        BookCover(
            title = title,
            progressPercent = 0,
            showProgress = false,
            letterSize = 20.sp,
            cornerRadius = 4.dp,
            cover = meta?.cover,
            modifier = Modifier.size(width = 40.dp, height = 60.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = c.text,
                fontFamily = RakSerif,
                fontWeight = FontWeight.Medium,
                fontSize = 16.sp,
                lineHeight = 19.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            MonoText(marker.label, c.muted, Modifier.padding(top = 4.dp))
            val snippet = marker.snippet
            if (!snippet.isNullOrEmpty()) {
                Text(
                    text = snippet,
                    color = c.muted,
                    fontSize = 13.sp,
                    lineHeight = 17.sp,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
    }
}

@Composable
fun EmptyBlock(
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val c = LocalRakColors.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 90.dp, start = 20.dp, end = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = title,
            color = c.text,
            fontFamily = RakSerif,
            fontWeight = FontWeight.Medium,
            fontSize = 22.sp,
            textAlign = TextAlign.Center,
        )
        Text(
            text = body,
            color = c.muted,
            fontSize = 14.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp, bottom = 18.dp),
        )
        if (actionLabel != null && onAction != null) {
            PillButton(text = actionLabel, onClick = onAction)
        }
    }
}

@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.shared.ui.wrapped

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxState
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.wrapped_home_body
import com.metrolist.shared.generated.resources.wrapped_home_card_dismissed
import com.metrolist.shared.generated.resources.wrapped_home_eyebrow
import com.metrolist.shared.generated.resources.wrapped_home_headline
import com.metrolist.shared.generated.resources.wrapped_home_time_plays
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.theme.liquidGlassActive
import com.metrolist.shared.ui.theme.liquidGlassRimGlow
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Clock

/** The Home card stays visible all year until it is swiped away or the recap is watched to its last chapter. */
internal fun wrappedHomeCardDue(today: LocalDate): Boolean =
    Settings.shared.wrappedCardDismissedYear != today.year

/**
 * A December Home card announcing this year's Metrolist Wrapped. Tapping opens the recap; swiping it away
 * retires it for the year and reports where Wrapped stays available through [onDismissed].
 */
@Composable
fun WrappedHomeCard(
    onClick: () -> Unit,
    onDismissed: (message: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val today = Clock.System.todayIn(TimeZone.currentSystemDefault())
    var dismissed by remember { mutableStateOf(false) }
    if (dismissed || !wrappedHomeCardDue(today)) return
    val message = stringResource(Res.string.wrapped_home_card_dismissed, today.year.toString())
    val state =
        remember {
            SwipeToDismissBoxState(SwipeToDismissBoxValue.Settled, positionalThreshold = { it * 0.4f })
        }
    SwipeToDismissBox(
        state = state,
        modifier = modifier,
        backgroundContent = {},
        onDismiss = {
            Settings.shared.wrappedCardDismissedYear = today.year
            dismissed = true
            onDismissed(message)
        },
    ) {
        WrappedHomeCardContent(today.year.toString(), onClick)
    }
}

@Composable
private fun WrappedHomeCardContent(
    year: String,
    onClick: () -> Unit,
) {
    val c = MaterialTheme.colorScheme
    var showTime by remember { mutableStateOf(false) }
    // The card follows the active theme palette, tinting the container with primary/secondary.
    val glass = liquidGlassActive()
    val container =
        if (glass) {
            c.surfaceContainer.copy(alpha = 0.72f)
        } else {
            if (c.surface.luminance() < 0.5f) c.primaryContainer else c.primaryFixed
        }
    val content = if (c.surface.luminance() < 0.5f) c.onPrimaryContainer else c.onPrimaryFixed
    val muted = c.onSurfaceVariant
    val ring = c.secondary.copy(alpha = 0.45f)
    val yearColor = c.primary
    Surface(
        onClick = onClick,
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .liquidGlassRimGlow(RoundedCornerShape(28.dp)),
        shape = RoundedCornerShape(28.dp),
        color = container,
        contentColor = content,
    ) {
        Box(Modifier.heightIn(min = 200.dp)) {
            // Decorative rings echo the reference card's overlapping glass circles.
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 12.dp, end = 20.dp)
                    .size(116.dp)
                    .border(1.dp, ring, CircleShape),
            )
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 54.dp, end = 108.dp)
                    .size(72.dp)
                    .background(Brush.radialGradient(listOf(ring, Color.Transparent)), CircleShape),
            )
            Box(
                Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 110.dp, bottom = 8.dp)
                    .size(84.dp)
                    .border(1.dp, ring.copy(alpha = 0.4f), CircleShape),
            )
            Column(Modifier.padding(24.dp).fillMaxWidth()) {
                Text(
                    stringResource(Res.string.wrapped_home_eyebrow, year),
                    style = wrappedLabelStyle(),
                    color = yearColor,
                )
                Text(
                    if (showTime) stringResource(Res.string.wrapped_home_time_plays) else year,
                    style =
                        TextStyle(
                            fontFamily = FontFamily(flexFont(900, width = 104f, round = 40f)),
                            fontSize = 64.sp,
                            lineHeight = 72.sp,
                        ),
                    color = yearColor,
                )
                Text(
                    stringResource(Res.string.wrapped_home_headline),
                    style = MaterialTheme.typography.titleMediumEmphasized,
                )
                Text(
                    stringResource(Res.string.wrapped_home_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = muted,
                )
            }
            Surface(
                onClick = {
                    if (!showTime) {
                        showTime = true
                    } else {
                        onClick()
                    }
                },
                modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp).size(56.dp),
                shape = CircleShape,
                color = c.tertiary.copy(alpha = 0.82f),
                contentColor = c.onTertiary,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(MetrolistIcons.AutoMirrored.Filled.ArrowForward, null)
                }
            }
        }
    }
}

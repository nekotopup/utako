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
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.icons.MetrolistIcons
import kotlinx.datetime.LocalDate
import kotlinx.datetime.Month
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Clock

/** The Home card runs through December until it is swiped away or the recap is watched to its last chapter. */
internal fun wrappedHomeCardDue(today: LocalDate): Boolean =
    today.month == Month.DECEMBER && Settings.shared.wrappedCardDismissedYear != today.year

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
    val dark = c.surface.luminance() < 0.5f
    // The card keeps a dark glass palette in both themes, matching the Encore reference.
    val container = if (dark) Color(0xFF17181C) else Color(0xFF23262B)
    val content = if (dark) Color(0xFFF1F2F7) else Color(0xFFFFFFFF)
    val muted = if (dark) Color(0xFFA4A9BC) else Color(0xFFC3C8D3)
    val glass = Color(0xFFB9C4CC)
    val onGlass = Color(0xFF17212B)
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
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
                    .border(1.dp, glass.copy(alpha = 0.28f), CircleShape),
            )
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 54.dp, end = 108.dp)
                    .size(72.dp)
                    .background(Brush.radialGradient(listOf(glass.copy(alpha = 0.34f), Color.Transparent)), CircleShape),
            )
            Box(
                Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 110.dp, bottom = 8.dp)
                    .size(84.dp)
                    .border(1.dp, glass.copy(alpha = 0.22f), CircleShape),
            )
            Column(Modifier.padding(24.dp).fillMaxWidth()) {
                Text(
                    stringResource(Res.string.wrapped_home_eyebrow, year),
                    style = wrappedLabelStyle(),
                    color = glass,
                )
                Text(
                    year,
                    style =
                        TextStyle(
                            fontFamily = FontFamily(flexFont(900, width = 104f, round = 40f)),
                            fontSize = 64.sp,
                            lineHeight = 72.sp,
                        ),
                    color = glass,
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
                onClick = onClick,
                modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp).size(56.dp),
                shape = CircleShape,
                color = glass.copy(alpha = 0.82f),
                contentColor = onGlass,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(MetrolistIcons.AutoMirrored.Filled.ArrowForward, null)
                }
            }
        }
    }
}

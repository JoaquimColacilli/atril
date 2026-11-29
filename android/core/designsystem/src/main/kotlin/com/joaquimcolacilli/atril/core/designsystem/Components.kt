package com.joaquimcolacilli.atril.core.designsystem

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class Tone { Live, Warning, Danger, Neutral }

@Composable
fun Tone.color(): Color =
    when (this) {
        Tone.Live -> AtrilTheme.colors.live
        Tone.Warning -> AtrilTheme.colors.warning
        Tone.Danger -> AtrilTheme.colors.danger
        Tone.Neutral -> AtrilTheme.colors.textSecondary
    }

@Composable
fun AtrilGlyph(
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    tint: Color = AtrilTheme.colors.brand,
) {
    Icon(
        painterResource(R.drawable.atril_glyph),
        contentDescription = null,
        modifier = modifier.size(size),
        tint = tint,
    )
}

@Composable
fun StatusDot(
    tone: Tone,
    modifier: Modifier = Modifier,
    size: Dp = 12.dp,
) {
    Box(modifier.size(size).background(tone.color(), CircleShape))
}

@Composable
fun StatusChip(
    text: String,
    tone: Tone,
    modifier: Modifier = Modifier,
    style: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.labelMedium,
) {
    val shape = RoundedCornerShape(8.dp)
    Row(
        modifier =
            modifier
                .background(AtrilTheme.colors.surfaceRaised, shape)
                .border(1.dp, if (tone == Tone.Neutral) AtrilTheme.colors.outline else tone.color(), shape)
                .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        StatusDot(tone, size = 10.dp)
        Text(text, style = style, color = AtrilTheme.colors.textPrimary)
    }
}

@Composable
fun AtrilPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = 56.dp),
        enabled = enabled,
        shape = MaterialTheme.shapes.medium,
        colors =
            ButtonDefaults.buttonColors(
                containerColor = AtrilTheme.colors.brand,
                contentColor = AtrilTheme.colors.background,
                disabledContainerColor = AtrilTheme.colors.surfaceRaised,
                disabledContentColor = AtrilTheme.colors.textSecondary,
            ),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 14.dp),
    ) {
        Text(text, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
    }
}

@Composable
fun AtrilSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = 56.dp),
        enabled = enabled,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.5.dp, AtrilTheme.colors.textSecondary.copy(alpha = 0.6f)),
        colors =
            ButtonDefaults.outlinedButtonColors(
                contentColor = AtrilTheme.colors.textPrimary,
                disabledContentColor = AtrilTheme.colors.textSecondary,
            ),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 14.dp),
    ) {
        Text(text, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
    }
}

@Composable
fun MessageScreen(
    title: String,
    modifier: Modifier = Modifier,
    body: String? = null,
    top: @Composable (() -> Unit)? = null,
    actions: @Composable ColumnScope.() -> Unit = {},
) {
    Box(
        modifier =
            modifier
                .fillMaxSize()
                .background(AtrilTheme.colors.background)
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState()),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth().padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.Start,
        ) {
            if (top != null) {
                top()
                Spacer(Modifier.height(24.dp))
            }
            Text(title, style = MaterialTheme.typography.headlineMedium, color = AtrilTheme.colors.textPrimary)
            if (body != null) {
                Spacer(Modifier.height(12.dp))
                Text(body, style = MaterialTheme.typography.bodyLarge, color = AtrilTheme.colors.textSecondary)
            }
            Spacer(Modifier.height(32.dp))
            Column(verticalArrangement = Arrangement.spacedBy(12.dp), content = actions)
        }
    }
}

@Composable
fun InlineNotice(
    text: String,
    tone: Tone,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .background(AtrilTheme.colors.surface, shape)
                .border(1.dp, tone.color(), shape)
                .padding(16.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        StatusDot(tone, Modifier.padding(top = 8.dp))
        Text(text, style = MaterialTheme.typography.bodyLarge, color = AtrilTheme.colors.textPrimary)
    }
}

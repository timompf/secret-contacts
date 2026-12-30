package de.timompf.secretcontacts.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.timompf.secretcontacts.R
import de.timompf.secretcontacts.ui.theme.World
import java.text.Normalizer
import java.util.Locale

fun initials(name: String): String {
    val parts = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() && it.first().isLetterOrDigit() }
    return when {
        parts.isEmpty() -> "?"
        parts.size == 1 -> parts[0].take(1).uppercase()
        else -> (parts.first().take(1) + parts.last().take(1)).uppercase()
    }
}

/**
 * Where the part of the name starts that the contact is sorted by, usually the last name. [sortKey] is the
 * lower-case key without accents, last name first. Returns the length of the name when there is no such part.
 */
fun sortedPartStart(displayName: String, sortKey: String): Int {
    fun plain(text: String) = Normalizer.normalize(text, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").lowercase(Locale.ROOT)
    if (plain(displayName) == sortKey) return 0
    var index = displayName.indexOf(' ')
    while (index >= 0) {
        if (sortKey.startsWith(plain(displayName.substring(index + 1)) + " ")) return index + 1
        index = displayName.indexOf(' ', index + 1)
    }
    return displayName.length
}

@Composable
fun Avatar(name: String, size: Dp = 42.dp, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.size(size).clip(CircleShape).background(MaterialTheme.colorScheme.surface).clearAndSetSemantics { },
        contentAlignment = Alignment.Center,
    ) {
        FixedSlotText {
            Text(
                text = initials(name),
                fontSize = (size.value * 0.36f).sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

/** Says what went wrong. Screen readers read it out as soon as it appears. */
@Composable
fun ErrorText(error: String?, modifier: Modifier = Modifier) {
    if (error != null) {
        Text(
            error,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
            modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
}

/** Eye or lock with the matching word, so that visibility is never shown by color alone. */
@Composable
fun VisibilityLabel(hidden: Boolean, modifier: Modifier = Modifier, prefix: String? = null) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        VisibilityIcon(hidden, Modifier.size(16.dp), MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(6.dp))
        val word = stringResource(if (hidden) R.string.hidden else R.string.visible)
        Text(
            if (prefix == null) word else "$prefix · $word",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            // With a large font the word at the end must not be cut off.
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun VisibilityIcon(hidden: Boolean, modifier: Modifier = Modifier, tint: Color = LocalContentColor.current) {
    Icon(if (hidden) Icons.Outlined.Lock else Icons.Outlined.Visibility, contentDescription = null, tint = tint, modifier = modifier)
}

/** A row on neutral ground that shows its world: light for visible things, dark for hidden ones. */
@Composable
fun WorldCard(hidden: Boolean, modifier: Modifier = Modifier, shape: Shape? = null, content: @Composable () -> Unit) {
    World(hidden) {
        val scheme = MaterialTheme.colorScheme
        Surface(
            modifier = modifier.fillMaxWidth(),
            shape = shape ?: MaterialTheme.shapes.medium,
            color = if (hidden) scheme.background else scheme.surface,
            contentColor = scheme.onSurface,
            content = content,
        )
    }
}

/** The one main action of a view. */
@Composable
fun PrimaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(horizontal = 22.dp),
    content: @Composable RowScope.() -> Unit,
) {
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp),
        enabled = enabled,
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
        contentPadding = contentPadding,
        content = content,
    )
}

/** Filled input without an outline. */
@Composable
fun FormField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier.fillMaxWidth(),
    placeholder: String? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    singleLine: Boolean = true,
    minLines: Int = 1,
    error: String? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    TextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        placeholder = placeholder?.let { { Text(it) } },
        trailingIcon = trailing,
        singleLine = singleLine,
        minLines = minLines,
        isError = error != null,
        keyboardOptions = keyboardOptions,
        visualTransformation = visualTransformation,
        textStyle = MaterialTheme.typography.titleMedium,
        shape = MaterialTheme.shapes.medium,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = scheme.surface,
            unfocusedContainerColor = scheme.surface,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            focusedLabelColor = scheme.onSurfaceVariant,
            unfocusedLabelColor = scheme.onSurfaceVariant,
            focusedPlaceholderColor = scheme.onSurfaceVariant,
            unfocusedPlaceholderColor = scheme.onSurfaceVariant,
            cursorColor = scheme.primary,
            errorContainerColor = scheme.surface,
            errorIndicatorColor = Color.Transparent,
        ),
        interactionSource = interaction,
        // The usual line at the bottom would stick out of the round corners.
        modifier = modifier
            .border(2.dp, if (error != null) scheme.error else if (focused) scheme.primary else Color.Transparent, MaterialTheme.shapes.medium)
            .semantics { if (error != null) error(error) },
    )
}

/** With a large font, controls beside a text leave it too little room. They then go below it. */
@Composable
fun largeFont(): Boolean = LocalDensity.current.fontScale >= 1.5f

/** For short labels in slots of a fixed width: they grow with the system font size, but not beyond the slot. */
@Composable
fun FixedSlotText(content: @Composable () -> Unit) {
    val density = LocalDensity.current
    CompositionLocalProvider(
        LocalDensity provides Density(density.density, density.fontScale.coerceAtMost(1.2f)),
        content = content,
    )
}

/** One line of a list: icon, value, explanation. Lines are separated by a hairline on top. */
@Composable
fun LineRow(
    icon: ImageVector?,
    title: String,
    subtitle: String?,
    modifier: Modifier = Modifier,
    iconTint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    subtitleColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    divider: Boolean = true,
    below: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    Column {
        if (divider) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(modifier.fillMaxWidth().heightIn(min = 68.dp).padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(16.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                if (!subtitle.isNullOrEmpty()) Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = subtitleColor)
                below?.invoke()
            }
            if (trailing != null) {
                Spacer(Modifier.width(8.dp))
                trailing()
            }
        }
    }
}

@Composable
fun coralSwitchColors(): SwitchColors {
    val scheme = MaterialTheme.colorScheme
    return SwitchDefaults.colors(
        checkedTrackColor = scheme.primaryContainer,
        checkedThumbColor = scheme.onPrimaryContainer,
        uncheckedTrackColor = scheme.outlineVariant,
        uncheckedThumbColor = scheme.onSurface,
        uncheckedBorderColor = scheme.outline,
    )
}

/** Flat card on neutral ground. */
@Composable
fun SectionCard(title: String?, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Column(Modifier.padding(vertical = 8.dp)) {
            if (title != null) {
                Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
            }
            content()
        }
    }
}

@Composable
fun EmptyState(
    icon: ImageVector,
    text: String,
    modifier: Modifier = Modifier,
    buttonLabel: String? = null,
    onClick: (() -> Unit)? = null,
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(16.dp))
        Text(text, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (buttonLabel != null && onClick != null) {
            Spacer(Modifier.height(20.dp))
            PrimaryButton(onClick = onClick) { Text(buttonLabel) }
        }
    }
}

/** Large title of the views on neutral ground. */
@Composable
fun ScreenTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.headlineMedium,
        modifier = modifier.padding(horizontal = 20.dp, vertical = 12.dp).semantics { heading() },
    )
}

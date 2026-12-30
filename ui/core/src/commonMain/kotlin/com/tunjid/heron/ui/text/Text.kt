package com.tunjid.heron.ui.text

import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight.Companion.Bold
import androidx.compose.ui.text.style.TextOverflow

@Composable
fun EmphasizedSingleLineOutlinedText(
    text: String,
    modifier: Modifier = Modifier,
    ellipsize: Boolean = true,
) {
    Text(
        modifier = modifier,
        text = text,
        color = MaterialTheme.colorScheme.outline,
        style = MaterialTheme.typography.bodyMediumEmphasized,
        overflow = if (ellipsize) TextOverflow.Ellipsis else TextOverflow.Clip,
        maxLines = 1,
    )
}

@Composable
fun BoldedText(
    text: String,
    modifier: Modifier = Modifier,
    ellipsize: Boolean = true,
) {
    Text(
        modifier = modifier,
        text = text,
        maxLines = if (ellipsize) 1 else Int.MAX_VALUE,
        overflow = if (ellipsize) TextOverflow.Ellipsis else TextOverflow.Clip,
        style = LocalTextStyle.current.copy(fontWeight = Bold),
    )
}

@Composable
fun SmallOutlinedText(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        modifier = modifier,
        text = text,
        overflow = TextOverflow.Ellipsis,
        maxLines = 1,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.outline,
    )
}

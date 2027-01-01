package com.aevonex.pursio.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.aevonex.pursio.engine.suggestTag
import com.aevonex.pursio.ui.theme.PT

/**
 * A tag is typed, never picked from a list. While typing, one suggestion shows inside the field: an existing
 * tag (or the closest spelling of one), otherwise "New". A name nobody has becomes a new tag when saved.
 */
@Composable
fun TagInput(value: String, onChange: (String) -> Unit, names: List<String>, modifier: Modifier = Modifier, hint: String = "Tag", onDone: (String) -> Unit = {}) {
    val t = PT.c
    val q = value.trim()
    val exact = names.firstOrNull { it.equals(q, true) }
    val offer = if (exact != null) null else suggestTag(q, names)
    Row(modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
        BasicTextField(value, { onChange(it.take(20)) }, Modifier.weight(1f).semantics { contentDescription = hint }, singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = t.tx), cursorBrush = SolidColor(t.pri),
            keyboardOptions = KeyboardOptions(capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Words, imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = { if (q.isNotEmpty()) onDone(exact ?: q) }),
            decorationBox = { inner -> Box { if (value.isEmpty()) Text(hint, color = t.mut, style = MaterialTheme.typography.bodyLarge); inner() } })
        if (q.isNotEmpty() && exact == null) {
            val label = offer ?: "New"
            Box(Modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button) { val pick = offer ?: q; onChange(pick); onDone(pick) }
                .semantics { contentDescription = if (offer != null) "Use tag $offer" else "Create tag $q" }, contentAlignment = Alignment.Center) {
                Text(label, color = t.priText, style = MaterialTheme.typography.labelLarge, maxLines = 1,
                    modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(t.pri.copy(alpha = .12f)).padding(horizontal = 14.dp, vertical = 10.dp))
            }
        }
    }
}

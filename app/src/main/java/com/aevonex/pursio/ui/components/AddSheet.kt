package com.aevonex.pursio.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.aevonex.pursio.ui.theme.PT

/** One thing the + button can add: where it goes, what it is called, one line saying what it is. */
data class AddOpt(val route: String, val label: String, val desc: String, val icon: ImageVector)

/** A list of places to go, such as the + button's menu on the Plan tab or a pocket on the pouch: a bottom sheet in the app's own colours instead of the plain system dropdown. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddSheet(options: List<AddOpt>, onDismiss: () -> Unit, title: String = "Add to your plan", onPick: (String) -> Unit) {
    val t = PT.c
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = t.surf, contentColor = t.tx) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp).padding(bottom = 16.dp)) {
            Text(title, color = t.tx, style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(8.dp))
            options.forEach { o ->
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(role = Role.Button) { onPick(o.route) }.heightIn(min = 64.dp).padding(horizontal = 4.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(t.surf2), contentAlignment = Alignment.Center) { Icon(o.icon, null, tint = t.priText, modifier = Modifier.size(22.dp)) }
                    Spacer(Modifier.width(16.dp))
                    Column {
                        Text(o.label, color = t.tx, style = MaterialTheme.typography.titleMedium)
                        Text(o.desc, color = t.mut, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

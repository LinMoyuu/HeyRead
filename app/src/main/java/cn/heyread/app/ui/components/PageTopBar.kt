package cn.heyread.app.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun PageTopBar(
    title: String,
    isRoot: Boolean,
    onBack: () -> Unit,
    titleContent: (@Composable () -> Unit)? = null,
    actions: @Composable () -> Unit = {},
) {
    Surface(color = MaterialTheme.colorScheme.background) {
        Row(
            Modifier.fillMaxWidth().height(64.dp).testTag("page-top-bar")
                .padding(start = if (isRoot) 16.dp else 4.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (!isRoot) {
                IconButton(onClick = onBack, modifier = Modifier.size(48.dp).testTag("page-back")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                }
                Spacer(Modifier.width(4.dp))
            }
            Box(
                Modifier.weight(1f).height(48.dp).testTag("page-title-slot"),
                contentAlignment = if (titleContent == null) Alignment.CenterStart else Alignment.Center,
            ) {
                if (titleContent != null) titleContent() else Text(
                    title,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("page-title"),
                )
            }
            Row(Modifier.height(48.dp), verticalAlignment = Alignment.CenterVertically) { actions() }
        }
    }
}

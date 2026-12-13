package com.example.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.UrlUtils
import com.example.ui.theme.FestiveGold

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LinkActionBottomSheet(
    url: String,
    onDismiss: () -> Unit,
    onOpenInMiniBrowser: (String) -> Unit,
    onOpenInMain: (String) -> Unit,
    onAddBookmark: (String) -> Unit,
    onCopyLink: (String) -> Unit,
    onOpenExternal: (String) -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            Text(
                text = UrlUtils.extractDomain(url),
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = url,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(12.dp))

            ListItem(
                headlineContent = { Text("Открыть в мини-браузере") },
                supportingContent = { Text("Поверх текущей страницы, не теряя место") },
                leadingContent = {
                    Icon(Icons.Rounded.OpenInBrowser, contentDescription = null, tint = FestiveGold)
                },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable {
                        onDismiss()
                        onOpenInMiniBrowser(url)
                    }
            )
            ListItem(
                headlineContent = { Text("Открыть в основном окне") },
                leadingContent = { Icon(Icons.Rounded.Language, contentDescription = null) },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable {
                        onDismiss()
                        onOpenInMain(url)
                    }
            )
            ListItem(
                headlineContent = { Text("Добавить в закладки") },
                leadingContent = { Icon(Icons.Rounded.BookmarkAdd, contentDescription = null) },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable {
                        onDismiss()
                        onAddBookmark(url)
                    }
            )
            ListItem(
                headlineContent = { Text(stringResource(R.string.mini_browser_copy_link)) },
                leadingContent = { Icon(Icons.Rounded.ContentCopy, contentDescription = null) },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable {
                        onDismiss()
                        onCopyLink(url)
                    }
            )
            ListItem(
                headlineContent = { Text(stringResource(R.string.mini_browser_open_external)) },
                leadingContent = { Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null) },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable {
                        onDismiss()
                        onOpenExternal(url)
                    }
            )
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

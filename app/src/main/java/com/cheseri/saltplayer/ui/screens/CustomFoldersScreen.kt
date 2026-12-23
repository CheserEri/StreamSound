@file:OptIn(com.moriafly.salt.ui.UnstableSaltUiApi::class)

package com.cheseri.saltplayer.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cheseri.saltplayer.AppContainer
import com.cheseri.saltplayer.R
import com.cheseri.saltplayer.ui.SaltListPage
import com.cheseri.saltplayer.ui.ThinDivider
import com.moriafly.salt.ui.Button
import com.moriafly.salt.ui.ButtonAppearance
import com.moriafly.salt.ui.Icon
import com.moriafly.salt.ui.dialog.InputDialog
import com.moriafly.salt.ui.SaltTheme
import com.moriafly.salt.ui.Text

@Composable
fun CustomFoldersScreen(
    container: AppContainer,
    onBack: () -> Unit
) {
    val settings by container.settingsStore.settings.collectAsState()
    val folders = settings.customFolders.toList().sorted()
    var showAdd by remember { mutableStateOf(false) }
    var pathText by remember { mutableStateOf("") }

    SaltListPage(title = stringResource(R.string.custom_folders), onBack = onBack) {
        item {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Button(
                    onClick = {
                        pathText = ""
                        showAdd = true
                    },
                    text = stringResource(R.string.x_add_folder),
                    appearance = ButtonAppearance.Subtle
                )
                Spacer(Modifier.padding(top = 8.dp))
                Text(
                    text = stringResource(R.string.x_custom_folder_hint),
                    color = SaltTheme.colors.subText,
                    fontSize = 12.sp
                )
            }
        }
        if (folders.isEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.x_no_custom_folders),
                    color = SaltTheme.colors.subText,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 20.dp)
                )
            }
        } else {
            items(folders, key = { it }) { folder ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Folder,
                        contentDescription = null,
                        tint = SaltTheme.colors.highlight,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = folder,
                        color = SaltTheme.colors.text,
                        fontSize = 14.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { container.settingsStore.removeCustomFolder(folder) }) {
                        Icon(
                            imageVector = Icons.Rounded.Delete,
                            contentDescription = stringResource(R.string.x_delete),
                            tint = SaltTheme.colors.subText
                        )
                    }
                }
                ThinDivider()
            }
        }
    }

    if (showAdd) {
        InputDialog(
            onDismissRequest = { showAdd = false },
            onConfirm = {
                val trimmed = pathText.trim()
                if (trimmed.isNotEmpty()) {
                    container.settingsStore.addCustomFolder(trimmed)
                }
                showAdd = false
            },
            onChange = { pathText = it },
            title = stringResource(R.string.x_add_folder),
            text = pathText,
            hint = stringResource(R.string.x_folder_path)
        )
    }
}

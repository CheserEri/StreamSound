@file:OptIn(com.moriafly.salt.ui.UnstableSaltUiApi::class)

package com.cheseri.saltplayer.ui.screens

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cheseri.saltplayer.AppContainer
import com.cheseri.saltplayer.R
import com.cheseri.saltplayer.data.RemoteServer
import com.cheseri.saltplayer.ui.SaltListPage
import com.cheseri.saltplayer.ui.ThinDivider
import com.moriafly.salt.ui.Button
import com.moriafly.salt.ui.ButtonAppearance
import com.moriafly.salt.ui.Icon
import com.moriafly.salt.ui.SaltTheme
import com.moriafly.salt.ui.Text
import com.moriafly.salt.ui.dialog.YesNoDialog
import kotlinx.coroutines.launch

@Composable
fun RemoteServersScreen(
    container: AppContainer,
    onBack: () -> Unit
) {
    val remoteState by container.remoteRepository.state.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var showEditor by remember { mutableStateOf(false) }
    var editId by remember { mutableStateOf<Long?>(null) }
    var formName by remember { mutableStateOf("") }
    var formUrl by remember { mutableStateOf("") }
    var formToken by remember { mutableStateOf("") }
    var formError by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<RemoteServer?>(null) }

    SaltListPage(title = stringResource(R.string.x_remote_servers), onBack = onBack) {
        item {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Button(
                    onClick = {
                        editId = null
                        formName = ""
                        formUrl = ""
                        formToken = ""
                        formError = null
                        showEditor = true
                    },
                    text = stringResource(R.string.x_add_server)
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.x_remote_streaming_note),
                    color = SaltTheme.colors.subText,
                    fontSize = 12.sp
                )
            }
        }
        if (remoteState.servers.isEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.x_no_servers_hint),
                    color = SaltTheme.colors.subText,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 20.dp)
                )
            }
        } else {
            items(remoteState.servers, key = { it.id }) { server ->
                val active = server.id == remoteState.activeServerId
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { container.remoteRepository.setActiveServer(server.id) }
                        .padding(start = 16.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (active) Icons.Rounded.CheckCircle else Icons.Rounded.Cloud,
                        contentDescription = null,
                        tint = if (active) SaltTheme.colors.highlight else SaltTheme.colors.subText
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = server.name,
                            color = if (active) SaltTheme.colors.highlight else SaltTheme.colors.text,
                            fontWeight = FontWeight.Medium,
                            fontSize = 16.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = server.baseUrl,
                            color = SaltTheme.colors.subText,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = {
                        editId = server.id
                        formName = server.name
                        formUrl = server.baseUrl
                        formToken = server.token
                        formError = null
                        showEditor = true
                    }) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = stringResource(R.string.x_edit_server),
                            tint = SaltTheme.colors.subText
                        )
                    }
                    IconButton(onClick = { deleting = server }) {
                        Icon(
                            imageVector = Icons.Rounded.Delete,
                            contentDescription = stringResource(R.string.x_delete_server),
                            tint = SaltTheme.colors.subText
                        )
                    }
                }
                ThinDivider()
            }
            item {
                if (remoteState.error != null) {
                    Text(
                        text = stringResource(R.string.x_server_connection_failed, remoteState.error ?: ""),
                        color = SaltTheme.colors.error,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(16.dp)
                    )
                }
                if (remoteState.snapshot != null) {
                    Text(
                        text = stringResource(R.string.x_server_track_count, remoteState.snapshot?.tracks?.size ?: 0),
                        color = SaltTheme.colors.subText,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }

    if (showEditor) {
        AlertDialog(
            onDismissRequest = { if (!saving) showEditor = false },
            title = {
                Text(
                    text = stringResource(if (editId == null) R.string.x_add_server else R.string.x_edit_server),
                    fontWeight = FontWeight.SemiBold
                )
            },
            text = {
                Column {
                    OutlinedTextField(
                        value = formName,
                        onValueChange = {
                            formName = it
                            formError = null
                        },
                        label = { Text(text = stringResource(R.string.x_server_name)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = formUrl,
                        onValueChange = {
                            formUrl = it
                            formError = null
                        },
                        label = { Text(text = stringResource(R.string.x_server_address)) },
                        placeholder = { Text(text = stringResource(R.string.x_server_address_hint)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = formToken,
                        onValueChange = {
                            formToken = it
                            formError = null
                        },
                        label = { Text(text = stringResource(R.string.x_server_token)) },
                        placeholder = { Text(text = stringResource(R.string.x_token_optional)) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (formError != null) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = formError ?: "",
                            color = SaltTheme.colors.error,
                            fontSize = 12.sp
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !saving,
                    onClick = {
                        val url = formUrl.trim()
                        if (url.isEmpty()) {
                            formError = context.getString(R.string.x_server_name_required)
                        } else if (!url.startsWith("http://") && !url.startsWith("https://")) {
                            formError = context.getString(R.string.x_server_url_invalid)
                        } else {
                            saving = true
                            formError = null
                            val name = formName.trim().ifEmpty { "StreamSound" }
                            scope.launch {
                                container.remoteRepository.saveServer(editId, name, url, formToken.trim())
                                    .onSuccess {
                                        Toast.makeText(
                                            context,
                                            context.getString(R.string.x_server_saved),
                                            Toast.LENGTH_SHORT
                                        ).show()
                                        saving = false
                                        showEditor = false
                                    }
                                    .onFailure { e ->
                                        formError = context.getString(
                                            R.string.x_server_connection_failed,
                                            e.message ?: ""
                                        )
                                        saving = false
                                    }
                            }
                        }
                    }
                ) {
                    Text(
                        text = stringResource(if (saving) R.string.x_loading else R.string.save),
                        color = SaltTheme.colors.highlight
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditor = false }, enabled = !saving) {
                    Text(text = stringResource(R.string.cancel), color = SaltTheme.colors.subText)
                }
            }
        )
    }

    deleting?.let { server ->
        YesNoDialog(
            onDismissRequest = { deleting = null },
            onConfirm = {
                container.remoteRepository.removeServer(server.id)
                deleting = null
            },
            title = stringResource(R.string.x_delete_server),
            content = stringResource(R.string.x_delete_server_confirm)
        )
    }
}

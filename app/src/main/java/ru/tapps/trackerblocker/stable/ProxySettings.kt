package ru.tapps.trackerblocker.stable

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.EOFException
import java.io.InputStream
import java.net.InetSocketAddress
import java.net.Socket

/**
 * Настройки SOCKS5-прокси для полного туннеля.
 *
 * Сам SOCKS5-клиент живёт в нативном стеке: сюда вынесены только ввод,
 * сохранение и проверка доступности прокси.
 */
@Composable
internal fun ProxySettingsSection(
    blockMode: String,
    onChanged: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val tunnelMode = blockMode == AppSettings.MODE_TUNNEL
    var enabled by remember { mutableStateOf(AppSettings.proxyEnabled()) }
    var host by remember { mutableStateOf(AppSettings.proxyHost()) }
    var port by remember { mutableStateOf(AppSettings.proxyPortRaw()) }
    var username by remember { mutableStateOf(AppSettings.proxyUsername()) }
    var password by remember { mutableStateOf(AppSettings.proxyPassword()) }
    var blockQuic by remember { mutableStateOf(AppSettings.proxyBlockQuic()) }
    var message by remember { mutableStateOf<String?>(null) }
    var messageIsError by remember { mutableStateOf(false) }
    var testing by remember { mutableStateOf(false) }
    var testOk by remember { mutableStateOf<Boolean?>(null) }
    val invalidText = stringResource(R.string.settings_proxy_invalid)
    val invalidCredentialsText = stringResource(R.string.settings_proxy_invalid_credentials)
    val appliedText = stringResource(R.string.settings_proxy_applied)

    // При смене режима блокировки настройки прокси могли измениться не из
    // этого экрана (в DNS-режиме прокси выключается) — синхронизируем поля.
    LaunchedEffect(blockMode) {
        enabled = AppSettings.proxyEnabled()
        host = AppSettings.proxyHost()
        port = AppSettings.proxyPortRaw()
        username = AppSettings.proxyUsername()
        password = AppSettings.proxyPassword()
        blockQuic = AppSettings.proxyBlockQuic()
        testOk = null
        message = null
    }

    SectionTitle(stringResource(R.string.settings_section_proxy))
    SettingsSwitch(
        text = stringResource(R.string.settings_proxy_enable),
        checked = enabled,
        enabled = tunnelMode,
        onCheckedChange = {
            enabled = it
            testOk = null
            message = null
            AppSettings.setProxyEnabled(it)
            onChanged()
        }
    )
    if (!tunnelMode) {
        Text(
            text = stringResource(R.string.settings_proxy_tunnel_only),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error
        )
        return
    }
    if (!enabled) return

    Spacer(Modifier.height(8.dp))
    OutlinedTextField(
        value = host,
        onValueChange = {
            host = it
            testOk = null
            message = null
        },
        label = { Text(stringResource(R.string.settings_proxy_host)) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
    Spacer(Modifier.height(8.dp))
    OutlinedTextField(
        value = port,
        onValueChange = {
            port = it.filter { ch -> ch.isDigit() }.take(5)
            testOk = null
            message = null
        },
        label = { Text(stringResource(R.string.settings_proxy_port)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.fillMaxWidth()
    )
    Spacer(Modifier.height(8.dp))
    OutlinedTextField(
        value = username,
        onValueChange = {
            username = it.take(127)
            testOk = null
            message = null
        },
        label = { Text(stringResource(R.string.settings_proxy_username)) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
    Spacer(Modifier.height(8.dp))
    OutlinedTextField(
        value = password,
        onValueChange = {
            password = it.take(127)
            testOk = null
            message = null
        },
        label = { Text(stringResource(R.string.settings_proxy_password)) },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        modifier = Modifier.fillMaxWidth()
    )

    Spacer(Modifier.height(8.dp))
    SettingsSwitch(
        text = stringResource(R.string.settings_proxy_block_quic),
        checked = blockQuic,
        onCheckedChange = {
            blockQuic = it
            AppSettings.setProxyBlockQuic(it)
            onChanged()
        }
    )
    Text(
        text = stringResource(R.string.settings_proxy_block_quic_hint),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )

    Spacer(Modifier.height(8.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
            onClick = {
                val cleanHost = AppSettings.normalizeProxyHost(host)
                val cleanPort = port.trim().toIntOrNull()
                testOk = null
                if (cleanHost.isEmpty() || cleanPort == null || cleanPort !in 1..65535) {
                    message = invalidText
                    messageIsError = true
                    return@Button
                }
                if (username.toByteArray(Charsets.UTF_8).size > 127 ||
                    password.toByteArray(Charsets.UTF_8).size > 127
                ) {
                    message = invalidCredentialsText
                    messageIsError = true
                    return@Button
                }
                AppSettings.setProxyHost(cleanHost)
                AppSettings.setProxyPortRaw(cleanPort.toString())
                AppSettings.setProxyUsername(username)
                AppSettings.setProxyPassword(password)
                message = appliedText
                messageIsError = false
                onChanged()
            },
            enabled = !testing
        ) {
            Text(stringResource(R.string.settings_proxy_apply))
        }
        Button(
            onClick = {
                val cleanHost = AppSettings.normalizeProxyHost(host)
                val cleanPort = port.trim().toIntOrNull()
                if (cleanHost.isEmpty() || cleanPort == null || cleanPort !in 1..65535) {
                    testOk = null
                    message = invalidText
                    messageIsError = true
                    return@Button
                }
                if (username.toByteArray(Charsets.UTF_8).size > 127 ||
                    password.toByteArray(Charsets.UTF_8).size > 127
                ) {
                    testOk = null
                    message = invalidCredentialsText
                    messageIsError = true
                    return@Button
                }
                testing = true
                testOk = null
                message = null
                scope.launch {
                    testOk = testSocks5(cleanHost, cleanPort, username, password)
                    testing = false
                }
            },
            enabled = !testing
        ) {
            Text(
                stringResource(
                    if (testing) R.string.settings_proxy_checking
                    else R.string.settings_proxy_check
                )
            )
        }
    }

    val resultText = when {
        testing -> null
        testOk == true -> stringResource(R.string.settings_proxy_ok)
        testOk == false -> stringResource(R.string.settings_proxy_fail)
        else -> message
    }
    if (resultText != null) {
        Text(
            text = resultText,
            style = MaterialTheme.typography.bodySmall,
            color = if (testOk == false || messageIsError) MaterialTheme.colorScheme.error
            else MaterialTheme.colorScheme.primary
        )
    }
    Text(
        text = stringResource(R.string.settings_proxy_note),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

/**
 * Проверяет SOCKS5-прокси: приветствие, при необходимости авторизация и
 * CONNECT к example.com:443. Полноценный TLS не нужен — достаточно, чтобы
 * прокси установил TCP-соединение с адресатом.
 */
private suspend fun testSocks5(
    host: String,
    port: Int,
    username: String,
    password: String
): Boolean = withContext(Dispatchers.IO) {
    try {
        Socket().use { socket ->
            socket.connect(InetSocketAddress(host, port), 7_000)
            socket.soTimeout = 7_000
            val out = socket.getOutputStream()
            val input = socket.getInputStream()

            val hasAuth = username.isNotEmpty() || password.isNotEmpty()
            out.write(if (hasAuth) byteArrayOf(5, 2, 0, 2) else byteArrayOf(5, 1, 0))
            out.flush()
            val greeting = ByteArray(2)
            readFully(input, greeting)
            if ((greeting[0].toInt() and 0xFF) != 5) return@withContext false

            when (greeting[1].toInt() and 0xFF) {
                0 -> Unit
                2 -> {
                    if (!hasAuth) return@withContext false
                    val userBytes = username.toByteArray(Charsets.UTF_8)
                    val passBytes = password.toByteArray(Charsets.UTF_8)
                    if (userBytes.size > 127 || passBytes.size > 127) return@withContext false
                    val auth = ByteArray(3 + userBytes.size + passBytes.size)
                    auth[0] = 1
                    auth[1] = userBytes.size.toByte()
                    userBytes.copyInto(auth, 2)
                    auth[2 + userBytes.size] = passBytes.size.toByte()
                    passBytes.copyInto(auth, 3 + userBytes.size)
                    out.write(auth)
                    out.flush()
                    val authReply = ByteArray(2)
                    readFully(input, authReply)
                    if ((authReply[1].toInt() and 0xFF) != 0) return@withContext false
                }
                else -> return@withContext false
            }

            val target = "example.com"
            val targetBytes = target.toByteArray(Charsets.UTF_8)
            val request = ByteArray(5 + targetBytes.size + 2)
            request[0] = 5
            request[1] = 1
            request[2] = 0
            request[3] = 3
            request[4] = targetBytes.size.toByte()
            targetBytes.copyInto(request, 5)
            request[5 + targetBytes.size] = 0x01
            request[6 + targetBytes.size] = 0xBB.toByte()
            out.write(request)
            out.flush()

            val reply = ByteArray(4)
            readFully(input, reply)
            if ((reply[0].toInt() and 0xFF) != 5) return@withContext false
            if ((reply[1].toInt() and 0xFF) != 0) return@withContext false

            val addressType = reply[3].toInt() and 0xFF
            val skip = when (addressType) {
                1 -> 4 + 2
                4 -> 16 + 2
                3 -> {
                    val length = ByteArray(1)
                    readFully(input, length)
                    (length[0].toInt() and 0xFF) + 2
                }
                else -> return@withContext false
            }
            readFully(input, ByteArray(skip))
            true
        }
    } catch (e: Exception) {
        false
    }
}

private fun readFully(input: InputStream, buffer: ByteArray) {
    var offset = 0
    while (offset < buffer.size) {
        val read = input.read(buffer, offset, buffer.size - offset)
        if (read < 0) throw EOFException()
        offset += read
    }
}

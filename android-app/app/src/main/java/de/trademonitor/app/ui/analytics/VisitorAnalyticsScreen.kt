package de.trademonitor.app.ui.analytics

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.webkit.HttpAuthHandler
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import de.trademonitor.app.ui.theme.*
import de.trademonitor.app.util.SecurePrefsManager

private const val VISITOR_ANALYTICS_URL = "https://tnickel-ki.de/analytics/visitors.html"
// The login is only ever offered to these hosts
private val VISITOR_ANALYTICS_HOSTS = setOf("tnickel-ki.de", "www.tnickel-ki.de")

@OptIn(ExperimentalMaterial3Api::class)
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun VisitorAnalyticsScreen(
    onBackClick: () -> Unit
) {
    val context = LocalContext.current
    var webViewInstance by remember { mutableStateOf<WebView?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var hasError by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    // Set while the server waits for a login that has to be entered by the user
    var pendingAuth by remember { mutableStateOf<HttpAuthHandler?>(null) }
    var loginRejected by remember { mutableStateOf(false) }

    pendingAuth?.let { handler ->
        AnalyticsLoginDialog(
            initialUsername = SecurePrefsManager.getAnalyticsCredentials(context)?.first ?: "",
            rejected = loginRejected,
            onLogin = { username, password ->
                pendingAuth = null
                SecurePrefsManager.saveAnalyticsCredentials(context, username, password)
                handler.proceed(username, password)
            },
            onCancel = {
                pendingAuth = null
                handler.cancel()
                onBackClick()
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Besucher-Analyse", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = {
                        if (webViewInstance?.canGoBack() == true) {
                            webViewInstance?.goBack()
                        } else {
                            onBackClick()
                        }
                    }) {
                        Icon(imageVector = Icons.Default.ArrowBack, contentDescription = "Zurück")
                    }
                },
                actions = {
                    IconButton(onClick = { webViewInstance?.reload() }) {
                        Icon(imageVector = Icons.Default.Refresh, contentDescription = "Aktualisieren")
                    }
                    IconButton(onClick = {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(VISITOR_ANALYTICS_URL))
                        context.startActivity(intent)
                    }) {
                        Icon(imageVector = Icons.Default.Share, contentDescription = "Im Browser öffnen")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        settings.apply {
                            javaScriptEnabled = true
                            domStorageEnabled = true
                            databaseEnabled = true
                            useWideViewPort = true
                            loadWithOverviewMode = true
                            setSupportZoom(true)
                            builtInZoomControls = true
                            displayZoomControls = false
                        }

                        webViewClient = object : WebViewClient() {
                            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                super.onPageStarted(view, url, favicon)
                                isLoading = true
                                hasError = false
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                super.onPageFinished(view, url)
                                isLoading = false
                            }

                            override fun onReceivedError(
                                view: WebView?,
                                request: WebResourceRequest?,
                                error: WebResourceError?
                            ) {
                                super.onReceivedError(view, request, error)
                                if (request?.isForMainFrame == true) {
                                    isLoading = false
                                    hasError = true
                                    errorMessage = error?.description?.toString() ?: "Fehler beim Laden der Seite"
                                }
                            }

                            override fun onReceivedHttpAuthRequest(
                                view: WebView?,
                                handler: HttpAuthHandler?,
                                host: String?,
                                realm: String?
                            ) {
                                if (handler == null) return
                                if (host !in VISITOR_ANALYTICS_HOSTS) {
                                    handler.cancel()
                                    return
                                }
                                // False once the server has rejected a login for this request
                                val firstAttempt = handler.useHttpAuthUsernamePassword()
                                val saved = SecurePrefsManager.getAnalyticsCredentials(ctx)
                                if (firstAttempt && saved != null) {
                                    handler.proceed(saved.first, saved.second)
                                } else {
                                    pendingAuth?.cancel()
                                    loginRejected = !firstAttempt
                                    pendingAuth = handler
                                }
                            }
                        }

                        loadUrl(VISITOR_ANALYTICS_URL)
                        webViewInstance = this
                    }
                },
                update = { webView ->
                    webViewInstance = webView
                }
            )

            if (isLoading) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter),
                    color = MaterialTheme.colorScheme.primary
                )
            }

            if (hasError) {
                Card(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Seite konnte nicht geladen werden",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = NeonRed
                        )
                        Text(
                            text = errorMessage ?: "Verbindungsfehler",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                        Button(
                            onClick = {
                                hasError = false
                                webViewInstance?.reload()
                            }
                        ) {
                            Text("Erneut versuchen")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AnalyticsLoginDialog(
    initialUsername: String,
    rejected: Boolean,
    onLogin: (String, String) -> Unit,
    onCancel: () -> Unit
) {
    var username by remember { mutableStateOf(initialUsername) }
    var password by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text("Anmeldung Besucher-Analyse") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (rejected) {
                    Text("Benutzername oder Passwort ist falsch.", color = NeonRed)
                }
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text("Benutzername") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Passwort") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onLogin(username.trim(), password) },
                enabled = username.isNotBlank() && password.isNotEmpty()
            ) { Text("Anmelden") }
        },
        dismissButton = {
            TextButton(onClick = onCancel) { Text("Abbrechen") }
        }
    )
}

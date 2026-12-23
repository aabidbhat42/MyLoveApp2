package com.example.myloveapp.ui.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.myloveapp.data.repository.DeepSeekRepository
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ApiKeySettingsScreen(
    repository: DeepSeekRepository,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currentApiKey = repository.getApiKey() ?: ""
    var apiKeyInput by remember { mutableStateOf(currentApiKey) }
    var showPassword by remember { mutableStateOf(false) }
    var showSuccess by remember { mutableStateOf(false) }
    var hasChanges by remember { mutableStateOf(false) }
    
    LaunchedEffect(apiKeyInput) {
        hasChanges = apiKeyInput != currentApiKey
    }
    
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text("API Configuration") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Text("←")
                    }
                }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "DeepSeek API Key",
                style = MaterialTheme.typography.headlineSmall
            )
            
            Text(
                text = "Enter your DeepSeek API key to use AI features. " +
                        "You can get your API key from https://platform.deepseek.com",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            
            Spacer(modifier = Modifier.height(8.dp))
            
            OutlinedTextField(
                value = apiKeyInput,
                onValueChange = { apiKeyInput = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("API Key") },
                placeholder = { Text("sk-...") },
                visualTransformation = if (showPassword) {
                    VisualTransformation.None
                } else {
                    PasswordVisualTransformation()
                },
                trailingIcon = {
                    IconButton(onClick = { showPassword = !showPassword }) {
                        Text(if (showPassword) "👁️" else "👁️‍🗨️")
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp)
            )
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        repository.saveApiKey(apiKeyInput)
                        showSuccess = true
                    },
                    modifier = Modifier.weight(1f),
                    enabled = apiKeyInput.isNotBlank() && hasChanges
                ) {
                    Text("Save API Key")
                }
                
                if (currentApiKey.isNotEmpty()) {
                    OutlinedButton(
                        onClick = {
                            repository.saveApiKey("")
                            apiKeyInput = ""
                            showSuccess = true
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        )
                    ) {
                        Text("Clear")
                    }
                }
            }
            
            if (showSuccess) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "✅ API key saved successfully!",
                        modifier = Modifier.padding(16.dp),
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
                LaunchedEffect(Unit) {
                    delay(3000)
                    showSuccess = false
                }
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer
                )
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "ℹ️ Note",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
                    )
                    Text(
                        text = "Your key is encrypted with a key held by Android Keystore and stored in this app's private storage. " +
                                "It is sent to DeepSeek when you use AI chat. " +
                                "Device encryption does not protect against every compromised-device or runtime attack; a production app should use a secure backend proxy.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
}


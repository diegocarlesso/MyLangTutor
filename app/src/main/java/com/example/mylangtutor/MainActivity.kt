@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.example.mylangtutor

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.mylangtutor.ui.theme.MyLangTutorTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            MyLangTutorTheme {
                val vm: ChatViewModel = viewModel()

                var baseUrlInput by remember { mutableStateOf(vm.baseUrl) }
                var tokenInput by remember { mutableStateOf(vm.appToken) }
                var messageInput by remember { mutableStateOf("") }
                var langExpanded by remember { mutableStateOf(false) }

                val listState = rememberLazyListState()
                val scope = rememberCoroutineScope()

                // Scroll automático para o fim quando chega mensagem nova
                LaunchedEffect(vm.messages.size) {
                    if (vm.messages.isNotEmpty()) {
                        scope.launch {
                            listState.animateScrollToItem(vm.messages.size - 1)
                        }
                    }
                }

                // Dialog de flashcards
                if (vm.flashcards.isNotEmpty()) {
                    AlertDialog(
                        onDismissRequest = { vm.clearFlashcards() },
                        confirmButton = {
                            TextButton(onClick = { vm.clearFlashcards() }) { Text("Fechar") }
                        },
                        title = { Text("Flashcards 🧠") },
                        text = {
                            val scroll = rememberScrollState()
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 420.dp)
                                    .verticalScroll(scroll)
                            ) {
                                vm.flashcards.forEachIndexed { idx, card ->
                                    ElevatedCard(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 6.dp)
                                    ) {
                                        Column(Modifier.padding(12.dp)) {
                                            Text(
                                                text = "Card ${idx + 1}",
                                                style = MaterialTheme.typography.labelLarge
                                            )
                                            Spacer(Modifier.height(8.dp))
                                            Text(
                                                text = "Frente:",
                                                style = MaterialTheme.typography.labelMedium
                                            )
                                            Text(card.front)
                                            Spacer(Modifier.height(8.dp))
                                            Text(
                                                text = "Verso:",
                                                style = MaterialTheme.typography.labelMedium
                                            )
                                            Text(card.back)
                                        }
                                    }
                                }
                            }
                        }
                    )
                }

                Scaffold(
                    topBar = {
                        TopAppBar(
                            title = { Text("My Lang Tutor") }
                        )
                    }
                ) { padding ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding)
                            .padding(12.dp)
                    ) {

                        // Base URL
                        OutlinedTextField(
                            value = baseUrlInput,
                            onValueChange = {
                                baseUrlInput = it
                                vm.updateBaseUrl(it)
                            },
                            label = { Text("Base URL (Vercel)") },
                            placeholder = { Text("https://lingua-proxy.vercel.app") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )

                        Spacer(Modifier.height(8.dp))

                        // Token
                        OutlinedTextField(
                            value = tokenInput,
                            onValueChange = {
                                tokenInput = it
                                vm.updateAppToken(it)
                            },
                            label = { Text("Token (APP_TOKEN)") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )

                        Spacer(Modifier.height(10.dp))

                        // Idioma + ações
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text("Idioma: ${vm.language}", style = MaterialTheme.typography.titleMedium)
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = if (vm.isLoading) "Tutor pensando…" else "Pronto",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }

                            Box {
                                Button(onClick = { langExpanded = true }, enabled = !vm.isLoading) {
                                    Text("Trocar")
                                }
                                DropdownMenu(
                                    expanded = langExpanded,
                                    onDismissRequest = { langExpanded = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Espanhol") },
                                        onClick = {
                                            langExpanded = false
                                            vm.updateLanguage("Espanhol")
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Italiano") },
                                        onClick = {
                                            langExpanded = false
                                            vm.updateLanguage("Italiano")
                                        }
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(10.dp))

                        // Botões extras: Treino + Flashcards
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { vm.quickDrill() },
                                enabled = !vm.isLoading,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("🎯 Treino 30s")
                            }

                            Button(
                                onClick = { vm.generateFlashcards() },
                                enabled = !vm.isLoading,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("🧠 Flashcards")
                            }
                        }

                        Spacer(Modifier.height(10.dp))

                        // Chat
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentPadding = PaddingValues(vertical = 8.dp)
                        ) {
                            items(vm.messages.toList()) { msg ->
                                val title = if (msg.role == "user") "Você" else "Tutor"
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp)
                                ) {
                                    Column(Modifier.padding(10.dp)) {
                                        Text(title, style = MaterialTheme.typography.labelLarge)
                                        Spacer(Modifier.height(4.dp))
                                        Text(msg.text)
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(8.dp))

                        // Input + Enviar
                        Row(Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = messageInput,
                                onValueChange = { messageInput = it },
                                label = { Text("Digite sua frase") },
                                modifier = Modifier.weight(1f),
                                enabled = !vm.isLoading
                            )

                            Spacer(Modifier.width(8.dp))

                            Button(
                                onClick = {
                                    vm.send(messageInput)
                                    messageInput = ""
                                },
                                enabled = !vm.isLoading
                            ) {
                                if (vm.isLoading) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Text("Enviar")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
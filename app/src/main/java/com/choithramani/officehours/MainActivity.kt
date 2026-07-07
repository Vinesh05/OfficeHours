package com.choithramani.officehours

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.*
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.*
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.choithramani.officehours.data.WifiLogEntry
import com.choithramani.officehours.ui.theme.OfficeHoursTheme

class MainActivity : ComponentActivity() {

    private lateinit var wifiDataManager: WifiDataManager

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val fineLocationGranted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] ?: false
        if (fineLocationGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            requestBackgroundLocation()
        }
    }

    private val requestBackgroundLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ -> }

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        wifiDataManager = WifiDataManager(this)
        enableEdgeToEdge()
        setContent {
            OfficeHoursTheme {
                var showDialog by remember { mutableStateOf(false) }
                var menuExpanded by remember { mutableStateOf(false) }
                val scope = rememberCoroutineScope()

                var selectedSsidForFilter by remember { 
                    mutableStateOf(wifiDataManager.targetSsids.firstOrNull() ?: "Wifi Name") 
                }

                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    topBar = {
                        TopAppBar(
                            title = { Text("Office Hours") },
                            actions = {
                                IconButton(onClick = { menuExpanded = true }) {
                                    Icon(Icons.Default.MoreVert, contentDescription = "Menu")
                                }
                                DropdownMenu(
                                    expanded = menuExpanded,
                                    onDismissRequest = { menuExpanded = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Add Wifi Name") },
                                        onClick = {
                                            menuExpanded = false
                                            showDialog = true
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Grant Permissions") },
                                        onClick = {
                                            menuExpanded = false
                                            checkAndRequestPermissions()
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Start Monitor") },
                                        onClick = {
                                            menuExpanded = false
                                            startWifiService()
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Stop Monitor") },
                                        onClick = {
                                            menuExpanded = false
                                            stopWifiService()
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Clear History") },
                                        onClick = {
                                            menuExpanded = false
                                            scope.launch {
                                                wifiDataManager.clearHistory(selectedSsidForFilter)
                                            }
                                        }
                                    )
                                }
                            }
                        )
                    }
                ) { innerPadding ->
                    WifiMonitorScreen(
                        wifiDataManager = wifiDataManager,
                        selectedSsid = selectedSsidForFilter,
                        onSsidSelected = { selectedSsidForFilter = it },
                        modifier = Modifier.padding(innerPadding)
                    )

                    if (showDialog) {
                        WifiNameDialog(
                            initialValue = "",
                            onDismiss = { showDialog = false },
                            onConfirm = { newName ->
                                wifiDataManager.addTargetSsid(newName)
                                selectedSsidForFilter = newName.trim('"')
                                showDialog = false
                            }
                        )
                    }
                }
            }
        }
    }

    private fun checkAndRequestPermissions() {
        val permissionsToRequest = mutableListOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissionsToRequest.add(Manifest.permission.POST_NOTIFICATIONS)
        }

        requestPermissionLauncher.launch(permissionsToRequest.toTypedArray())
    }

    private fun requestBackgroundLocation() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            if (ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.ACCESS_BACKGROUND_LOCATION
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                requestBackgroundLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
            }
        }
    }

    private fun startWifiService() {
        val serviceIntent = Intent(this, WifiScanningService::class.java)
        ContextCompat.startForegroundService(this, serviceIntent)
    }

    private fun stopWifiService() {
        val serviceIntent = Intent(this, WifiScanningService::class.java)
        stopService(serviceIntent)
    }
}

@Composable
fun WifiMonitorScreen(
    wifiDataManager: WifiDataManager,
    selectedSsid: String,
    onSsidSelected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val uniqueSsids by wifiDataManager.getUniqueSsids().collectAsState(initial = emptyList())
    val logs by wifiDataManager.getLogsForSsid(selectedSsid).collectAsState(initial = emptyList())
    var expanded by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            OutlinedCard(
                onClick = { expanded = true },
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .padding(16.dp)
                        .fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Filtering: $selectedSsid",
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                }
            }

            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                modifier = Modifier.fillMaxWidth(0.9f)
            ) {
                // Ensure all target SSIDs are options, plus anything in history
                val options = (uniqueSsids + wifiDataManager.targetSsids).distinct().sorted()
                options.forEach { ssid ->
                    DropdownMenuItem(
                        text = { Text(ssid) },
                        onClick = {
                            onSsidSelected(ssid)
                            expanded = false
                        }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(logs) { log ->
                LogItem(log, wifiDataManager)
            }
        }
    }
}

@Composable
fun WifiNameDialog(
    initialValue: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var text by remember { mutableStateOf(initialValue) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Wifi Name") },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text("New Target SSID") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(onClick = { onConfirm(text) }) {
                Text("Add")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun LogItem(log: WifiLogEntry, wifiDataManager: WifiDataManager) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(text = "Date: ${log.date}", style = MaterialTheme.typography.titleMedium)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(text = "Start: ${wifiDataManager.formatTime(log.firstTime)}")
                Text(text = "End: ${wifiDataManager.formatTime(log.lastTime)}")
            }
            Text(
                text = "Duration: ${wifiDataManager.getDurationString(log.firstTime, log.lastTime)}",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

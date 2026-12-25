package com.example.smarttasbih

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat

class MainActivity : ComponentActivity() {

    private var externalCountState = mutableStateOf<Int?>(null)

    private val countReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == FloatingTasbihService.ACTION_COUNT_UPDATED) {
                val updated = intent.getIntExtra(FloatingTasbihService.EXTRA_COUNT, 0)
                externalCountState.value = updated
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val filter = IntentFilter(FloatingTasbihService.ACTION_COUNT_UPDATED)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(countReceiver, filter, RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            registerReceiver(countReceiver, filter)
        }

        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    TasbihScreen(externalCount = externalCountState.value)
                }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        unregisterReceiver(countReceiver)
    }
}

@Composable
fun TasbihScreen(externalCount: Int?) {
    val context = LocalContext.current
    var items by remember { mutableStateOf(defaultDhikrList) }
    var selectedIndex by remember { mutableStateOf(0) }
    var overlayGranted by remember { mutableStateOf(Settings.canDrawOverlays(context)) }

    val currentItem = items[selectedIndex]

    LaunchedEffect(externalCount) {
        if (externalCount != null) {
            items = items.mapIndexed { idx, item ->
                if (idx == selectedIndex) item.copy(current = externalCount) else item
            }
        }
    }

    fun updateCurrentCount(newCount: Int) {
        items = items.mapIndexed { idx, item ->
            if (idx == selectedIndex) item.copy(current = newCount) else item
        }
        if (Settings.canDrawOverlays(context)) {
            val intent = Intent(context, FloatingTasbihService::class.java).apply {
                putExtra(FloatingTasbihService.EXTRA_COUNT, newCount)
            }
            ContextCompat.startForegroundService(context, intent)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "المسبحة الذكية",
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(12.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(items) { index, item ->
                    FilterChip(
                        selected = index == selectedIndex,
                        onClick = { selectedIndex = index },
                        label = { Text(item.title) }
                    )
                }
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(text = currentItem.title, fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "${currentItem.current} / ${currentItem.target}",
                fontSize = 44.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(24.dp))
            Button(
                onClick = { updateCurrentCount(currentItem.current + 1) },
                modifier = Modifier
                    .size(160.dp)
            ) {
                Text(text = "سبّح (+1)", fontSize = 22.sp)
            }
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedButton(onClick = { updateCurrentCount(0) }) {
                Text("تصفير العداد")
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (!overlayGranted) {
                Button(
                    onClick = {
                        val intent = Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:${context.packageName}")
                        )
                        context.startActivity(intent)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("منح صلاحية الظهور فوق التطبيقات")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        overlayGranted = Settings.canDrawOverlays(context)
                        if (overlayGranted) {
                            val intent = Intent(context, FloatingTasbihService::class.java).apply {
                                putExtra(FloatingTasbihService.EXTRA_COUNT, currentItem.current)
                            }
                            ContextCompat.startForegroundService(context, intent)
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("تشغيل العائمة")
                }

                OutlinedButton(
                    onClick = {
                        context.stopService(Intent(context, FloatingTasbihService::class.java))
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("إيقاف العائمة")
                }
            }
        }
    }
}

package com.itollab.tasklock

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                MaterialTheme {
                    Surface(modifier = Modifier.fillMaxSize()) { HomeScreen() }
                }
            }
        }
    }
}

@Composable
fun HomeScreen() {
    val ctx = LocalContext.current
    val store = remember { Store(ctx) }
    var tick by remember { mutableIntStateOf(0) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) tick++ }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }
    LaunchedEffect(Unit) {
        ContextCompat.startForegroundService(ctx, Intent(ctx, LockService::class.java))
    }
    @Suppress("UNUSED_VARIABLE") val refresh = tick

    var addFor by remember { mutableStateOf<Slot?>(null) }
    val city = CITIES[store.cityIndex.coerceIn(0, CITIES.size - 1)]
    val times = Prayer.times(city.lat, city.lng)
    val tasks = store.tasks()
    val done = store.doneToday()
    val fmt = SimpleDateFormat("HH:mm", Locale.US)

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { Text("قفل المهام", style = MaterialTheme.typography.headlineMedium) }
            item { PermissionsCard { tick++ } }
            Slot.values().forEach { slot ->
                item(key = slot.name) {
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp)) {
                            Text(
                                "${slot.ar} — ${fmt.format(Date(times.getValue(slot)))}",
                                style = MaterialTheme.typography.titleMedium
                            )
                            tasks.filter { it.slot == slot }.forEach { t ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(
                                        checked = t.id in done,
                                        onCheckedChange = {
                                            store.setDone(t.id, it)
                                            tick++
                                        }
                                    )
                                    Text(t.title, Modifier.weight(1f))
                                    TextButton(onClick = {
                                        store.removeTask(t.id)
                                        tick++
                                    }) { Text("حذف") }
                                }
                            }
                            TextButton(onClick = { addFor = slot }) { Text("+ إضافة مهمة") }
                        }
                    }
                }
            }
            item { SettingsCard(store) { tick++ } }
        }

        addFor?.let { slot ->
            var title by remember { mutableStateOf("") }
            AlertDialog(
                onDismissRequest = { addFor = null },
                title = { Text("مهمة جديدة — ${slot.ar}") },
                text = {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        singleLine = true,
                        label = { Text("اسم المهمة") }
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        if (title.isNotBlank()) store.addTask(title.trim(), slot)
                        addFor = null
                        tick++
                    }) { Text("إضافة") }
                },
                dismissButton = { TextButton(onClick = { addFor = null }) { Text("إلغاء") } }
            )
        }
    }
}

@Composable
fun PermissionsCard(onChange: () -> Unit) {
    val ctx = LocalContext.current
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        onChange()
    }
    val overlayOk = Settings.canDrawOverlays(ctx)
    val battOk = ctx.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(ctx.packageName)
    val notifOk = Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED

    if (!(overlayOk && battOk && notifOk)) {
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("صلاحيات مطلوبة لعمل القفل", style = MaterialTheme.typography.titleMedium)
                if (!overlayOk) {
                    Button(onClick = {
                        ctx.startActivity(
                            Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${ctx.packageName}"))
                        )
                    }) { Text("السماح بالظهور فوق التطبيقات") }
                }
                if (!notifOk) {
                    Button(onClick = { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }) {
                        Text("السماح بالإشعارات")
                    }
                }
                if (!battOk) {
                    Button(onClick = {
                        ctx.startActivity(
                            Intent(
                                Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                                Uri.parse("package:${ctx.packageName}")
                            )
                        )
                    }) { Text("استثناء التطبيق من توفير البطارية") }
                }
            }
        }
    }
}

@Composable
fun Stepper(label: String, value: Int, unit: String, onSet: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("$label $value$unit", Modifier.weight(1f))
        OutlinedButton(onClick = { onSet((value - 5).coerceAtLeast(5)) }) { Text("−") }
        Spacer(Modifier.width(8.dp))
        OutlinedButton(onClick = { onSet((value + 5).coerceAtMost(180)) }) { Text("+") }
    }
}

@Composable
fun SettingsCard(store: Store, onChange: () -> Unit) {
    val ctx = LocalContext.current
    var menu by remember { mutableStateOf(false) }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("الإعدادات", style = MaterialTheme.typography.titleMedium)
            Box {
                OutlinedButton(onClick = { menu = true }) {
                    Text("المدينة: ${CITIES[store.cityIndex.coerceIn(0, CITIES.size - 1)].name}")
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    CITIES.forEachIndexed { i, c ->
                        DropdownMenuItem(
                            text = { Text(c.name) },
                            onClick = {
                                store.cityIndex = i
                                menu = false
                                onChange()
                            }
                        )
                    }
                }
            }
            Stepper("القفل يبدأ قبل الوقت بـ", store.leadMin, " دقيقة") {
                store.leadMin = it
                onChange()
            }
            Stepper("أقصى مدة للقفل بعد دخول الوقت:", store.overrunMin, " دقيقة") {
                store.overrunMin = it
                onChange()
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("تفعيل القفل", Modifier.weight(1f))
                Switch(checked = store.lockEnabled, onCheckedChange = {
                    store.lockEnabled = it
                    onChange()
                })
            }
            Button(onClick = {
                ctx.startActivity(Intent(ctx, LockActivity::class.java).putExtra("test", true))
            }) { Text("جرّب شاشة القفل الآن") }
        }
    }
}

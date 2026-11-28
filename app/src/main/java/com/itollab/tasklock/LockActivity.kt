package com.itollab.tasklock

import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import kotlinx.coroutines.delay

class LockActivity : ComponentActivity() {
    companion object {
        @Volatile var visible = false
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val test = intent.getBooleanExtra("test", false)
        val store = Store(this)

        setShowWhenLocked(true)
        setTurnScreenOn(true)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {}
        })

        setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                MaterialTheme {
                    LockScreen(
                        store = store,
                        test = test,
                        onFinish = { finish() },
                        onEmergency = { emergency() }
                    )
                }
            }
        }
    }

    // زر الطوارئ: يفتح الاتصال ويوقف القفل 90 ثانية (ضرورة أمان)
    private fun emergency() {
        LockState.pausedUntil = System.currentTimeMillis() + 90_000L
        startActivity(Intent(Intent.ACTION_DIAL).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    override fun onResume() {
        super.onResume()
        visible = true
    }

    override fun onPause() {
        visible = false
        super.onPause()
    }
}

@Composable
fun LockScreen(store: Store, test: Boolean, onFinish: () -> Unit, onEmergency: () -> Unit) {
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(2000)
            tick++
        }
    }
    @Suppress("UNUSED_VARIABLE") val refresh = tick

    val slot: Slot? =
        if (test) (store.tasks().firstOrNull()?.slot ?: Slot.FAJR) else LockLogic.activeLockSlot(store)

    if (slot == null) {
        LaunchedEffect(Unit) { onFinish() }
    } else {
        val done = store.doneToday()
        val tasks = store.tasks().filter { it.slot == slot }
        Surface(color = Color(0xFF0F172A), modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier.fillMaxSize().padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("قبل ${slot.ar}", color = Color.White, style = MaterialTheme.typography.headlineMedium)
                Text("أنجز مهامك لتفتح التلفون", color = Color(0xFFCBD5E1))
                Spacer(Modifier.height(24.dp))
                if (tasks.isEmpty()) {
                    Text("ما في مهام لهذا الوقت", color = Color.White)
                }
                tasks.forEach { t ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = t.id in done,
                            onCheckedChange = {
                                store.setDone(t.id, it)
                                tick++
                            }
                        )
                        Text(t.title, color = Color.White)
                    }
                }
                Spacer(Modifier.height(32.dp))
                if (test) {
                    Button(onClick = onFinish) { Text("إنهاء التجربة") }
                } else {
                    OutlinedButton(onClick = onEmergency) { Text("اتصال طوارئ") }
                }
            }
        }
    }
}

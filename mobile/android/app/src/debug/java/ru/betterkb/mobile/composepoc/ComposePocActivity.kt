package ru.betterkb.mobile.composepoc

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import ru.betterkb.mobile.logging.DebugLog
import ru.betterkb.mobile.logging.DebugMetrics

class ComposePocActivity : ComponentActivity() {
    private lateinit var holder: ComposePocStateHolder

    override fun onCreate(savedInstanceState: Bundle?) {
        val startNs = System.nanoTime()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        DebugLog.init(applicationContext)
        holder = ComposePocStateHolder(applicationContext, startNs)
        if (DebugLog.isEnabled()) {
            DebugMetrics.increment("compose.poc.open")
            DebugLog.i(ComposePocStateHolder.TAG, "ev=compose.poc.start")
        }
        setContent {
            ComposePocApp(holder)
        }
        holder.startEngine()
    }

    override fun onPause() {
        holder.onPause()
        super.onPause()
    }

    override fun onDestroy() {
        holder.close()
        super.onDestroy()
    }
}

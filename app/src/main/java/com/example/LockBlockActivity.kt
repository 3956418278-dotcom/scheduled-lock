package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.example.data.model.LockReason
import com.example.domain.LockWindowPolicy
import com.example.ui.components.LockShieldContent
import com.example.ui.theme.ZhiLvTheme
import kotlinx.coroutines.delay

class LockBlockActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val pkg = intent.getStringExtra(EXTRA_PACKAGE_NAME)
        val label = intent.getStringExtra(EXTRA_APP_LABEL) ?: "已锁定应用"
        val reasonRaw = intent.getStringExtra(EXTRA_REASON)
        val reason = runCatching {
            LockReason.valueOf(reasonRaw ?: LockReason.QUOTA_EXCEEDED.name)
        }.getOrDefault(LockReason.QUOTA_EXCEEDED)

        val app = application as ZhiLvApplication

        setContent {
            ZhiLvTheme(darkTheme = true) {
                var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
                LaunchedEffect(Unit) {
                    while (true) {
                        nowMillis = System.currentTimeMillis()
                        delay(1_000L)
                    }
                }
                val countdown = (LockWindowPolicy.nextMorningEightMillis(nowMillis) - nowMillis)
                    .coerceAtLeast(0L)

                BackHandler {
                    goHomeAndFinish()
                }

                LockShieldContent(
                    appLabel = label,
                    packageName = pkg,
                    reason = reason,
                    countdownMillis = countdown,
                    loadIcon = { targetPkg -> app.repository.loadAppIcon(targetPkg) },
                    onExitHome = { goHomeAndFinish() },
                    isPreview = false
                )
            }
        }
    }

    private fun goHomeAndFinish() {
        val homeIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        runCatching { startActivity(homeIntent) }
        finish()
    }

    companion object {
        const val EXTRA_PACKAGE_NAME = "extra_package_name"
        const val EXTRA_APP_LABEL = "extra_app_label"
        const val EXTRA_REASON = "extra_reason"
    }
}

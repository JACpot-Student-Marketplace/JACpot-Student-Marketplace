package com.example.multiplatformapplication

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.example.multiplatformapplication.auth.installSessionStore
import com.example.multiplatformapplication.navigation.LaunchLinks
import com.example.multiplatformapplication.state.installChatReadStore

// Launcher apps read the result from this extra; keep it in sync with them.
private const val RESULT_EXTRA = "resultData"

class MainActivity : ComponentActivity() {
    private val replyToLauncher: (String) -> Unit = { result ->
        setResult(RESULT_OK, Intent().putExtra(RESULT_EXTRA, result))
        finish()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        installSessionStore(this)
        installChatReadStore(this)
        LaunchLinks.reply = replyToLauncher
        // A rotation recreates the activity with the same intent, so only read the link on the first start.
        if (savedInstanceState == null) intent?.dataString?.let(LaunchLinks::open)
        setContent {
            App()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.dataString?.let(LaunchLinks::open)
    }

    override fun onDestroy() {
        if (LaunchLinks.reply === replyToLauncher) LaunchLinks.reply = null
        super.onDestroy()
    }
}

@Preview
@Composable
fun AppAndroidPreview() {
    App()
}

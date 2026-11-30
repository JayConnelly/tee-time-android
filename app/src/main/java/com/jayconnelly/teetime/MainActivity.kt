package com.jayconnelly.teetime

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import com.jayconnelly.teetime.ui.HomeRoute
import com.jayconnelly.teetime.ui.HomeViewModel
import com.jayconnelly.teetime.ui.TeeTimeTheme

class MainActivity : ComponentActivity() {
    private val viewModel: HomeViewModel by viewModels()

    private val micPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) viewModel.startTalking()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TeeTimeTheme {
                HomeRoute(
                    viewModel = viewModel,
                    onTalk = { ensureMicThenTalk() },
                )
            }
        }
    }

    private fun ensureMicThenTalk() {
        val granted = ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        if (granted) {
            viewModel.startTalking()
        } else {
            micPermission.launch(Manifest.permission.RECORD_AUDIO)
        }
    }
}

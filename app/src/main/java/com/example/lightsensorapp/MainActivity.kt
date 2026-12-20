package com.example.lightsensorapp

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.example.lightsensorapp.ui.components.LightDashboardScreen
import com.example.lightsensorapp.ui.theme.LightSensorAppTheme
import com.example.lightsensorapp.ui.viewmodel.LightViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: LightViewModel by viewModels {
        LightViewModel.Factory(applicationContext)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            LightSensorAppTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    LightDashboardScreen(viewModel = viewModel)
                }
            }
        }
    }
}

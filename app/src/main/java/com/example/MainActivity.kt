package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.KsuStoreAppRoot
import com.example.ui.viewmodel.KsuStoreViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val container = (application as KsuStoreApp).container
        val factory = KsuStoreViewModel.Factory(
            storeRepository = container.storeRepository,
            preferencesRepository = container.preferencesRepository,
            compatibilityEngine = container.compatibilityEngine
        )

        setContent {
            val viewModel: KsuStoreViewModel = viewModel(factory = factory)
            KsuStoreAppRoot(viewModel = viewModel)
        }
    }
}

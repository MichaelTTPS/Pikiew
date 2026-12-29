package com.example.pikiew

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.pikiew.v2.data.FirestoreMunicipalityRepository
import com.example.pikiew.v2.data.PreferencesMunicipalitySelectionStore
import com.example.pikiew.v2.ui.MunicipalityRoute
import com.example.pikiew.v2.ui.MunicipalityViewModel
import com.example.pikiew.v2.ui.PikiewV2Theme
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                require(modelClass == MunicipalityViewModel::class.java)
                return MunicipalityViewModel(
                    FirestoreMunicipalityRepository(FirebaseFirestore.getInstance()),
                    PreferencesMunicipalitySelectionStore(applicationContext)
                ) as T
            }
        }
        val viewModel = ViewModelProvider(this, factory)[MunicipalityViewModel::class.java]
        setContent {
            PikiewV2Theme {
                MunicipalityRoute(viewModel)
            }
        }
    }
}

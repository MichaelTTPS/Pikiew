package com.example.pikiew

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.pikiew.v2.data.FirebaseAccountRepository
import com.example.pikiew.v2.data.FirestoreBusinessApplicationRepository
import com.example.pikiew.v2.data.FirestoreCatalogRepository
import com.example.pikiew.v2.data.FirestoreFavoritesRepository
import com.example.pikiew.v2.data.FirestoreMunicipalityRepository
import com.example.pikiew.v2.data.PreferencesMunicipalitySelectionStore
import com.example.pikiew.v2.ui.MunicipalityRoute
import com.example.pikiew.v2.ui.MunicipalityViewModel
import com.example.pikiew.v2.ui.PikiewV2Theme
import com.example.pikiew.v2.ui.account.AccountViewModel
import com.example.pikiew.v2.ui.catalog.CatalogViewModel
import com.example.pikiew.v2.ui.favorites.FavoritesViewModel
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                val firestore = FirebaseFirestore.getInstance()
                return when (modelClass) {
                    MunicipalityViewModel::class.java -> MunicipalityViewModel(
                        FirestoreMunicipalityRepository(firestore),
                        PreferencesMunicipalitySelectionStore(applicationContext)
                    ) as T
                    AccountViewModel::class.java -> AccountViewModel(
                        FirebaseAccountRepository(FirebaseAuth.getInstance(), firestore)
                    ) as T
                    FavoritesViewModel::class.java -> FavoritesViewModel(
                        FirestoreFavoritesRepository(FirebaseAuth.getInstance(), firestore)
                    ) as T
                    CatalogViewModel::class.java -> CatalogViewModel(FirestoreCatalogRepository(firestore)) as T
                    else -> error("Unsupported ViewModel")
                }
            }
        }
        val viewModel = ViewModelProvider(this, factory)[MunicipalityViewModel::class.java]
        val catalogViewModel = ViewModelProvider(this, factory)[CatalogViewModel::class.java]
        val accountViewModel = ViewModelProvider(this, factory)[AccountViewModel::class.java]
        val favoritesViewModel = ViewModelProvider(this, factory)[FavoritesViewModel::class.java]
        favoritesViewModel.observeAccount(accountViewModel.state)
        val businessRepository = FirestoreBusinessApplicationRepository(FirebaseAuth.getInstance(), FirebaseFirestore.getInstance())
        setContent {
            PikiewV2Theme {
                MunicipalityRoute(viewModel, catalogViewModel, accountViewModel, favoritesViewModel, businessRepository)
            }
        }
    }
}

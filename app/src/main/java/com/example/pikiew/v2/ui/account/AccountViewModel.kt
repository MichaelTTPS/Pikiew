package com.example.pikiew.v2.ui.account

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.pikiew.v2.domain.AccountRepository

class AccountViewModel(repository: AccountRepository) : ViewModel() {
    val controller = AccountController(repository, viewModelScope)
    val state = controller.state
}

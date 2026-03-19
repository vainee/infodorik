package com.example.infodorik

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class SettingsViewModel(app: Application) : AndroidViewModel(app) {

    private val store = CredentialsStore(app)

    private val _user = MutableStateFlow(store.user)
    val user = _user.asStateFlow()

    private val _password = MutableStateFlow(store.password)
    val password = _password.asStateFlow()

    fun setUser(value: String) { _user.value = value }
    fun setPassword(value: String) { _password.value = value }

    fun save() {
        store.user = _user.value
        store.password = _password.value
    }
}

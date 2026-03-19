package com.example.infodorik

import android.content.Context
import com.example.sdk.OdorikClient
import com.example.sdk.OdorikConfig
import io.ktor.client.engine.okhttp.OkHttp

fun Context.createOdorikClient(): OdorikClient {
    val creds = CredentialsStore(this)
    return OdorikClient(
        config = OdorikConfig(user = creds.user, password = creds.password),
        engine = OkHttp,
    )
}

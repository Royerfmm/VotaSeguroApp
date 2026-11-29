package com.votaseguro.mobile

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.votaseguro.mobile.ui.VotaSeguroNavHost
import com.votaseguro.mobile.ui.theme.VotaSeguroTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as VotaSeguroApplication).container
        setContent {
            VotaSeguroTheme {
                VotaSeguroNavHost(container)
            }
        }
    }
}

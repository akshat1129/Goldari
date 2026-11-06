package com.akshat.staffregister

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.akshat.staffregister.ui.navigation.StaffNavHost
import com.akshat.staffregister.ui.theme.StaffTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            StaffTheme {
                StaffNavHost()
            }
        }
    }
}

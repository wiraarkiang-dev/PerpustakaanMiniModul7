package com.wira.perpustakaanminimodul4

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.wira.perpustakaanminimodul4.navigation.LibraryApp
import com.wira.perpustakaanminimodul4.notifications.LibraryNotifier

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        LibraryNotifier.createChannel(this)
        setContent { LibraryApp() }
    }
}
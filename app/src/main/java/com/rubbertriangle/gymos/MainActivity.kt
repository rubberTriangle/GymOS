package com.rubbertriangle.gymos

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.rubbertriangle.gymos.data.Repo
import com.rubbertriangle.gymos.reminder.Reminders
import com.rubbertriangle.gymos.ui.GymApp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Repo.init(this)
        Reminders.schedule(this)
        setContent { GymApp() }
    }
}

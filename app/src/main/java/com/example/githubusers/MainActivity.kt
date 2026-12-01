package com.example.githubusers

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.githubusers.ui.theme.GitHubUsersTheme
import com.example.githubusers.ui.users.UsersViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            GitHubUsersTheme {
                // creating the ViewModel creates the Retrofit service
                val vm: UsersViewModel = viewModel()
                Scaffold(modifier = Modifier.fillMaxSize()) { padding ->
                    Text("Service created: ${vm.service}", modifier = Modifier.padding(padding))
                }
            }
        }
    }
}

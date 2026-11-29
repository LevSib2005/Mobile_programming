package com.example.mobile_programming.presentation.ui

import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.fragment.app.Fragment
import com.example.mygame.R
import com.example.mygame.android.AndroidLauncher

class GameFragment : Fragment(R.layout.fragment_game) {
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        view.findViewById<View>(R.id.btnStart).setOnClickListener {
            startActivity(Intent(requireContext(), AndroidLauncher::class.java))
        }
    }
}

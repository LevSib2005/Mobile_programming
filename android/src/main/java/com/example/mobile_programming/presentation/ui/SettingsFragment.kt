package com.example.mobile_programming.presentation.ui

import android.os.Bundle
import android.view.View
import android.widget.SeekBar
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.example.mobile_programming.data.local.GameSettings
import com.example.mobile_programming.presentation.settings.SettingsViewModel
import com.example.mygame.R
import org.koin.androidx.viewmodel.ext.android.viewModel

class SettingsFragment : Fragment(R.layout.fragment_settings) {
    private val viewModel: SettingsViewModel by viewModel()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val durationView = view.findViewById<TextView>(R.id.tvRoundTimeValue)
        val seekBar = view.findViewById<SeekBar>(R.id.sbRoundTime)
        val start = viewModel.roundDurationSeconds
        val min = GameSettings.MIN_DURATION
        val step = GameSettings.DURATION_STEP

        durationView.text = getString(R.string.arena_duration_value, start)
        seekBar.max = (GameSettings.MAX_DURATION - min) / step
        seekBar.progress = (start - min) / step
        seekBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(bar: SeekBar, progress: Int, fromUser: Boolean) {
                if (!fromUser) return
                val seconds = min + progress * step
                viewModel.roundDurationSeconds = seconds
                durationView.text = getString(R.string.arena_duration_value, seconds)
            }

            override fun onStartTrackingTouch(bar: SeekBar) = Unit
            override fun onStopTrackingTouch(bar: SeekBar) = Unit
        })
    }
}

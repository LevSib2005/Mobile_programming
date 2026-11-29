package com.example.mobile_programming.presentation.ui

import android.os.Bundle
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.mobile_programming.domain.models.ScoreRecord
import com.example.mobile_programming.presentation.records.RecordsViewModel
import com.example.mygame.R
import kotlinx.coroutines.launch
import org.koin.androidx.viewmodel.ext.android.viewModel

class RecordsFragment : Fragment(R.layout.fragment_records) {
    private val viewModel: RecordsViewModel by viewModel()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val top = view.findViewById<LinearLayout>(R.id.topContainer)
        val personal = view.findViewById<LinearLayout>(R.id.personalContainer)
        val sort = view.findViewById<Spinner>(R.id.spRecordSort)

        sort.adapter = ArrayAdapter.createFromResource(
            requireContext(), R.array.arena_record_sort, android.R.layout.simple_spinner_item
        ).apply { setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item) }
        sort.setSelection(if (viewModel.byDeaths.value) 1 else 0)
        sort.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>, row: View?, position: Int, id: Long) {
                viewModel.setSortByDeaths(position == 1)
            }

            override fun onNothingSelected(parent: AdapterView<*>) = Unit
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.rankings.collect { rankings ->
                    render(top, rankings.overall)
                    render(personal, rankings.personal)
                }
            }
        }
    }

    private fun render(container: LinearLayout, records: List<ScoreRecord>) {
        container.removeAllViews()
        if (records.isEmpty()) {
            container.addView(TextView(container.context).apply { setText(R.string.arena_no_records) })
            return
        }

        records.forEachIndexed { index, record ->
            val row = layoutInflater.inflate(R.layout.item_record, container, false)
            row.findViewById<TextView>(R.id.tvPlace).text = getString(R.string.arena_rank, index + 1)
            row.findViewById<TextView>(R.id.tvName).text = record.playerName
            row.findViewById<TextView>(R.id.tvScore).text = record.score.toString()
            row.findViewById<TextView>(R.id.tvSettings).text =
                getString(R.string.arena_record_details, record.deaths, record.roundTime)
            container.addView(row)
        }
    }
}

package io.github.heqichang.focus.ui.history

import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.Observer
import androidx.lifecycle.ViewModelProvider
import androidx.recyclerview.widget.DividerItemDecoration
import androidx.recyclerview.widget.LinearLayoutManager
import io.github.heqichang.focus.R
import io.github.heqichang.focus.databinding.ActivityHistoryBinding

class HistoryActivity : AppCompatActivity() {

    private lateinit var binding: ActivityHistoryBinding
    private lateinit var viewModel: HistoryViewModel
    private lateinit var adapter: FocusSessionAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityHistoryBinding.inflate(layoutInflater)
        setContentView(binding.root)

        viewModel = ViewModelProvider(this)[HistoryViewModel::class.java]

        setupToolbar()
        setupRecyclerView()
        setupObservers()
    }

    override fun onResume() {
        super.onResume()
        viewModel.loadSessions()
    }

    private fun setupToolbar() {
        binding.ibBack.setOnClickListener {
            finish()
        }
        binding.ibClear.setOnClickListener {
            showClearAllConfirm()
        }
    }

    private fun setupRecyclerView() {
        adapter = FocusSessionAdapter()
        adapter.onLongClickDelete = { id ->
            showDeleteConfirm(id)
        }
        binding.rvSessions.adapter = adapter
        binding.rvSessions.layoutManager = LinearLayoutManager(this)
        binding.rvSessions.addItemDecoration(
            DividerItemDecoration(this, DividerItemDecoration.VERTICAL)
        )
    }

    private fun setupObservers() {
        viewModel.sessions.observe(this, Observer { list ->
            adapter.submitList(list)
            binding.layoutEmpty.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
        })
        viewModel.totalCount.observe(this, Observer {
            updateStats()
        })
        viewModel.totalMinutes.observe(this, Observer {
            updateStats()
        })
    }

    private fun showClearAllConfirm() {
        AlertDialog.Builder(this)
            .setTitle(R.string.history_clear_dialog_title)
            .setMessage(R.string.history_clear_dialog_message)
            .setNegativeButton(R.string.history_dialog_cancel, null)
            .setPositiveButton(R.string.history_clear_dialog_confirm) { _, _ ->
                viewModel.clearAll()
            }
            .show()
    }

    private fun showDeleteConfirm(id: Long) {
        AlertDialog.Builder(this)
            .setTitle(R.string.history_delete_dialog_title)
            .setMessage(R.string.history_delete_dialog_message)
            .setNegativeButton(R.string.history_dialog_cancel, null)
            .setPositiveButton(R.string.history_delete_dialog_confirm) { _, _ ->
                viewModel.deleteSession(id)
            }
            .show()
    }

    private fun updateStats() {
        val count = viewModel.totalCount.value ?: 0
        val min = viewModel.totalMinutes.value ?: 0L
        val h = min / 60
        val m = min % 60
        binding.tvStats.text = getString(R.string.history_stats_format, count, h, m)
    }
}

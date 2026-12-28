package com.onebitmonochrome.blacksbbox.view.gms

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Switch
import androidx.lifecycle.ViewModelProvider
import androidx.recyclerview.widget.LinearLayoutManager
import cbfg.rvadapter.RVAdapter
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.onebitmonochrome.blacksbbox.R
import com.onebitmonochrome.blacksbbox.bean.GmsBean
import com.onebitmonochrome.blacksbbox.databinding.ActivityGmsBinding
import com.onebitmonochrome.blacksbbox.util.InjectionUtil
import com.onebitmonochrome.blacksbbox.util.inflate
import com.onebitmonochrome.blacksbbox.util.toast
import com.onebitmonochrome.blacksbbox.view.base.LoadingActivity

class GmsManagerActivity : LoadingActivity() {

    private lateinit var viewModel: GmsViewModel
    private lateinit var mAdapter: RVAdapter<GmsBean>
    private val viewBinding: ActivityGmsBinding by inflate()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(viewBinding.root)
        initToolbar(viewBinding.toolbarLayout.toolbar, R.string.gms_manager, true)
        initViewModel()
        initRecyclerView()
    }

    private fun initViewModel() {
        viewModel = ViewModelProvider(this, InjectionUtil.getGmsFactory())[GmsViewModel::class.java]
        showLoading()
        viewModel.mInstalledLiveData.observe(this) {
            hideLoading()
            mAdapter.setItems(it)
        }
        viewModel.mUpdateInstalledLiveData.observe(this) { result ->
            if (result == null) {
                return@observe
            }
            val items = mAdapter.getItems()
            for (index in items.indices) {
                val bean = items[index]
                if (bean.userID == result.userID) {
                    if (result.success) {
                        bean.isInstalledGms = result.isInstalledGms
                        bean.hasGmsTraces = result.hasGmsTraces
                    }
                    mAdapter.replaceAt(index, bean)
                    break
                }
            }
            hideLoading()
            if (result.success) {
                toast(result.msg)
            } else {
                MaterialAlertDialogBuilder(this)
                        .setTitle(R.string.gms_manager)
                        .setMessage(result.msg)
                        .setPositiveButton(R.string.done, null)
                        .show()
            }
        }
        viewModel.getInstalledUser()
    }

    private fun initRecyclerView() {
        mAdapter =
                RVAdapter<GmsBean>(this, GmsAdapter { bean -> wipeGms(bean.userID) })
                        .bind(viewBinding.recyclerView)
                        .setItemClickListener { view, item, _ ->
                            val checkbox = view.findViewById<Switch>(R.id.checkbox)
                            if (item.isInstalledGms) {
                                uninstallGms(item.userID, checkbox)
                            } else {
                                installGms(item.userID, checkbox)
                            }
                        }
        viewBinding.recyclerView.layoutManager = LinearLayoutManager(this)
    }

    private fun installGms(userID: Int, checkbox: Switch) {
        MaterialAlertDialogBuilder(this)
                .setTitle(R.string.enable_gms)
                .setMessage(
                        getString(R.string.enable_gms_hint) +
                                "\n\n" +
                                getString(R.string.enable_gms_warning)
                )
                .setPositiveButton(R.string.done) { _, _ ->
                    showLoading()
                    viewModel.installGms(userID)
                }
                .setNegativeButton(R.string.cancel) { _, _ -> checkbox.isChecked = !checkbox.isChecked }
                .setOnCancelListener { checkbox.isChecked = !checkbox.isChecked }
                .show()
    }

    private fun uninstallGms(userID: Int, checkbox: Switch) {
        MaterialAlertDialogBuilder(this)
                .setTitle(R.string.disable_gms)
                .setMessage(R.string.disable_gms_hint)
                .setPositiveButton(R.string.done) { _, _ ->
                    showLoading()
                    viewModel.uninstallGms(userID)
                }
                .setNegativeButton(R.string.cancel) { _, _ -> checkbox.isChecked = !checkbox.isChecked }
                .setOnCancelListener { checkbox.isChecked = !checkbox.isChecked }
                .show()
    }

    private fun wipeGms(userID: Int) {
        MaterialAlertDialogBuilder(this)
                .setTitle(R.string.wipe_gms)
                .setMessage(R.string.wipe_gms_hint)
                .setPositiveButton(R.string.done) { _, _ ->
                    showLoading()
                    viewModel.wipeGms(userID)
                }
                .setNegativeButton(R.string.cancel, null)
                .show()
    }

    companion object {
        fun start(context: Context) {
            val intent = Intent(context, GmsManagerActivity::class.java)
            context.startActivity(intent)
        }
    }
}

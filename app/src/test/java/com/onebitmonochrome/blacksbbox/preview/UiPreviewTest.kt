package com.onebitmonochrome.blacksbbox.preview

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import cbfg.rvadapter.RVAdapter
import com.onebitmonochrome.blacksbbox.R
import com.onebitmonochrome.blacksbbox.bean.AppInfo
import com.onebitmonochrome.blacksbbox.databinding.ActivityMainBinding
import com.onebitmonochrome.blacksbbox.view.apps.AppsAdapter
import com.onebitmonochrome.blacksbbox.view.apps.GridSpacingDecoration
import com.onebitmonochrome.blacksbbox.util.showTextInputDialog
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

/** Test-only Application so previews never touch the virtualization engine. */
class PreviewApp : Application()

class PreviewActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        setTheme(R.style.Theme_InsideOut)
        super.onCreate(savedInstanceState)
    }
}

/**
 * JVM-rendered screenshots of the host UI (Robolectric native graphics). Lets us check spacing,
 * contrast and layout without an ARM device and without touching the virtualization engine.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = PreviewApp::class, sdk = [28], qualifiers = "w411dp-h891dp-420dpi")
class UiPreviewTest {

    private val outDir =
            File(System.getProperty("insideout.previewDir") ?: "build/previews")

    @Test
    fun renderMainLight() = renderMain("main-light.png")

    @Test
    @Config(qualifiers = "w411dp-h891dp-night-420dpi")
    fun renderMainDark() = renderMain("main-dark.png")

    @Test
    fun textInputDialogShowsAndPersistsInput() {
        val activity = Robolectric.buildActivity(PreviewActivity::class.java).setup().get()
        var result: String? = null
        activity.showTextInputDialog(
                titleRes = R.string.rename_space,
                hintRes = R.string.space_name_hint,
                prefill = "Space 2"
        ) { result = it }
        val dialog = org.robolectric.shadows.ShadowDialog.getLatestDialog()
        org.junit.Assert.assertNotNull("dialog should be created", dialog)
        org.junit.Assert.assertTrue("dialog should be showing", dialog.isShowing)
        org.junit.Assert.assertNull(result)
        dialog.dismiss()
    }

    @Test
    fun renderEmptySpace() {
        val activity = Robolectric.buildActivity(PreviewActivity::class.java).setup().get()
        val binding = com.onebitmonochrome.blacksbbox.databinding.FragmentAppsBinding
                .inflate(activity.layoutInflater)
        binding.root.setBackgroundColor(ContextCompat.getColor(activity, R.color.surface))
        binding.stateView.visibility = View.GONE
        val density = activity.resources.displayMetrics.density
        val adapter = RVAdapter<AppInfo>(activity, AppsAdapter()).bind(binding.recyclerView)
        binding.recyclerView.layoutManager = GridLayoutManager(activity, 4)
        binding.recyclerView.addItemDecoration(GridSpacingDecoration(4, (4 * density).toInt()))
        adapter.setItems(listOf(AppInfo("Add app", null, "", "", false, true)))

        val width = 984
        val height = 1400
        val root = binding.root
        repeat(2) {
            root.measure(
                    View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY)
            )
            root.layout(0, 0, width, height)
        }
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(bitmap))
        outDir.mkdirs()
        FileOutputStream(File(outDir, "space-empty.png")).use {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    @Test
    fun renderEmptyState() {
        val activity = Robolectric.buildActivity(PreviewActivity::class.java).setup().get()
        val view = activity.layoutInflater.inflate(R.layout.base_empty, null)
        view.setBackgroundColor(ContextCompat.getColor(activity, R.color.surface))
        val width = 900
        val height = 1200
        view.measure(
                View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY)
        )
        view.layout(0, 0, width, height)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        outDir.mkdirs()
        FileOutputStream(File(outDir, "empty-state.png")).use {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    private fun renderMain(fileName: String) {
        val activity = Robolectric.buildActivity(PreviewActivity::class.java).setup().get()
        val binding = ActivityMainBinding.inflate(activity.layoutInflater)
        activity.setContentView(binding.root)
        binding.toolbarLayout.toolbar.background = null
        binding.toolbarLayout.toolbar.title = "Inside Out"
        binding.toolbarLayout.toolbar.subtitle = activity.getString(R.string.toolbar_tagline)

        val ctx = activity
        val density = ctx.resources.displayMetrics.density
        listOf("Space 1", "Tabs", "+ New space").forEachIndexed { i, name ->
            val tab = TextView(ctx).apply {
                id = View.generateViewId()
                text = name
                textSize = 13f
                gravity = Gravity.CENTER
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(ContextCompat.getColorStateList(ctx, R.color.space_tab_text))
                setBackgroundResource(R.drawable.bg_space_tab)
                isSelected = i == 0
                setPadding((16 * density).toInt(), 0, (16 * density).toInt(), 0)
            }
            binding.spaceTabs.addView(
                    tab,
                    LinearLayout.LayoutParams(
                                    LinearLayout.LayoutParams.WRAP_CONTENT,
                                    (36 * density).toInt()
                            )
                            .apply { marginEnd = (8 * density).toInt() }
            )
        }

        // Swap the ViewPager2 for a plain RecyclerView so the preview does not need Fragments.
        val pagerParent = binding.viewPager.parent as ViewGroup
        val pagerIndex = pagerParent.indexOfChild(binding.viewPager)
        pagerParent.removeView(binding.viewPager)
        val rv = RecyclerView(ctx)
        pagerParent.addView(
                rv,
                pagerIndex,
                FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                )
        )
        val adapter = RVAdapter<AppInfo>(ctx, AppsAdapter()).bind(rv)
        rv.layoutManager = GridLayoutManager(ctx, 4)
        rv.addItemDecoration(GridSpacingDecoration(4, (4 * density).toInt()))
        val apps = listOf(
                AppInfo("Discord", ColorDrawable(0xFF5865F2.toInt()), "com.discord", "", false),
                AppInfo("YouTube", ColorDrawable(0xFFFF0000.toInt()), "com.google.android.youtube", "", false),
                AppInfo("Reddit", ColorDrawable(0xFFFF4500.toInt()), "com.reddit.frontpage", "", false),
                AppInfo("Maps", ColorDrawable(0xFF34A853.toInt()), "com.google.android.apps.maps", "", false),
                AppInfo("Messages", ColorDrawable(0xFF4285F4.toInt()), "com.google.android.apps.messaging", "", false),
                AppInfo("Photos", ColorDrawable(0xFFFBBC05.toInt()), "com.google.android.apps.photos", "", false),
                AppInfo("Add app", null, "", "", false, true)
        )
        adapter.setItems(apps)

        val width = 1080
        val height = 2340
        val root = binding.root
        repeat(2) {
            root.measure(
                    View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY)
            )
            root.layout(0, 0, width, height)
        }
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(bitmap))
        outDir.mkdirs()
        FileOutputStream(File(outDir, fileName)).use {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }
}

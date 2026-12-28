package com.onebitmonochrome.blacksbbox.util

import android.content.Context
import android.text.InputType
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import androidx.annotation.StringRes
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.onebitmonochrome.blacksbbox.R

/** Small helpers for consistent, Material 3 styled dialogs. */

fun Context.materialDialog(): MaterialAlertDialogBuilder = MaterialAlertDialogBuilder(this)

fun Context.dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

/**
 * Shows a dialog with a single validated text field (used for space names and shortcut names).
 * The callback receives the trimmed text; blank input is rejected by keeping the dialog open.
 */
fun Context.showTextInputDialog(
        @StringRes titleRes: Int,
        @StringRes hintRes: Int,
        prefill: String,
        @StringRes positiveRes: Int = R.string.save,
        allowBlank: Boolean = false,
        onPositive: (String) -> Unit
) {
    val inputLayout =
            TextInputLayout(this).apply {
                hint = getString(hintRes)
                boxBackgroundMode = TextInputLayout.BOX_BACKGROUND_OUTLINE
            }
    val editText =
            TextInputEditText(inputLayout.context).apply {
                inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
                setText(prefill)
                setSelection(text?.length ?: 0)
                maxLines = 1
            }
    // TextInputLayout extends LinearLayout and expects LinearLayout.LayoutParams here.
    inputLayout.addView(
            editText,
            LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
            )
    )
    val container =
            FrameLayout(this).apply {
                setPadding(dp(24), dp(8), dp(24), 0)
                addView(
                        inputLayout,
                        FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.WRAP_CONTENT
                        )
                )
            }
    val dialog =
            MaterialAlertDialogBuilder(this)
                    .setTitle(titleRes)
                    .setView(container)
                    .setPositiveButton(positiveRes, null)
                    .setNegativeButton(R.string.cancel, null)
                    .create()
    dialog.setOnShowListener {
        dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val value = editText.text?.toString()?.trim().orEmpty()
            if (value.isEmpty() && !allowBlank) {
                inputLayout.error = getString(R.string.name_required)
                return@setOnClickListener
            }
            inputLayout.error = null
            dialog.dismiss()
            onPositive(value)
        }
    }
    dialog.show()
    editText.requestFocus()
}

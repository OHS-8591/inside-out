package com.onebitmonochrome.blacksbbox.view.apps

import android.graphics.Rect
import android.view.View
import androidx.recyclerview.widget.RecyclerView

/** Evenly spaces grid tiles: outer edges get padding, inner gaps get 2x half spacing. */
class GridSpacingDecoration(
        private val spanCount: Int,
        private val spacing: Int
) : RecyclerView.ItemDecoration() {

    override fun getItemOffsets(
            outRect: Rect,
            view: View,
            parent: RecyclerView,
            state: RecyclerView.State
    ) {
        val position = parent.getChildAdapterPosition(view)
        if (position == RecyclerView.NO_POSITION) {
            outRect.set(0, 0, 0, 0)
            return
        }
        val column = position % spanCount
        outRect.left = (spacing * column / spanCount)
        outRect.right = spacing - (spacing * (column + 1) / spanCount)
        if (position >= spanCount) {
            outRect.top = spacing
        }
    }
}

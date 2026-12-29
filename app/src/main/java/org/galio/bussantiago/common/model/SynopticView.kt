package org.galio.bussantiago.common.model

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.util.AttributeSet
import androidx.appcompat.view.ContextThemeWrapper
import androidx.appcompat.widget.AppCompatTextView
import androidx.core.graphics.toColorInt
import org.galio.bussantiago.R
import org.galio.bussantiago.shared.SynopticModel

class SynopticView(
  context: Context,
  attrs: AttributeSet?
) : AppCompatTextView(ContextThemeWrapper(context, R.style.Synoptic), attrs) {

  fun render(synopticModel: SynopticModel) {
    val synopticBackground = this.background as GradientDrawable
    val color = runCatching { synopticModel.style.toColorInt() }.getOrDefault(Color.DKGRAY)
    synopticBackground.setColor(color)
    this.text = synopticModel.getSynopticFormatted()
  }
}

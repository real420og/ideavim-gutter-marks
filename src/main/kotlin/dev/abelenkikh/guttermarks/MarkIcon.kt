package dev.abelenkikh.guttermarks

import com.intellij.ui.JBColor
import com.intellij.util.ui.JBUI
import java.awt.Component
import java.awt.Font
import java.awt.Graphics
import javax.swing.Icon

class MarkIcon(private val marks: String) : Icon {
    private val height = JBUI.scale(14)
    private val horizontalPadding = JBUI.scale(2)

    override fun getIconWidth(): Int = JBUI.scale(maxOf(14, 8 * marks.length)) + horizontalPadding * 2
    override fun getIconHeight(): Int = height

    override fun paintIcon(component: Component?, graphics: Graphics, x: Int, y: Int) {
        val oldFont = graphics.font
        val oldColor = graphics.color
        try {
            graphics.font = oldFont.deriveFont(Font.BOLD, JBUI.scale(11f))
            graphics.color = JBColor.foreground()
            val metrics = graphics.fontMetrics
            val tx = x + horizontalPadding
            val ty = y + (height - metrics.height) / 2 + metrics.ascent
            graphics.drawString(marks, tx, ty)
        } finally {
            graphics.font = oldFont
            graphics.color = oldColor
        }
    }
}

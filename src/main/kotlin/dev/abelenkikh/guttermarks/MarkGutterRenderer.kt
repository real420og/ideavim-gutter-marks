package dev.abelenkikh.guttermarks

import com.intellij.openapi.editor.markup.GutterIconRenderer
import javax.swing.Icon

class MarkGutterRenderer(private val marks: String) : GutterIconRenderer() {
    override fun getIcon(): Icon = MarkIcon(marks)
    override fun getTooltipText(): String = "IdeaVim marks: ${marks.toCharArray().joinToString(" ")}" 
    override fun getAlignment(): Alignment = Alignment.LEFT

    override fun equals(other: Any?): Boolean = other is MarkGutterRenderer && other.marks == marks
    override fun hashCode(): Int = marks.hashCode()
}

package dev.abelenkikh.guttermarks

import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.options.Configurable
import com.intellij.ui.components.JBCheckBox
import com.intellij.ui.components.JBLabel
import com.intellij.ui.components.JBTextField
import com.intellij.util.ui.FormBuilder
import javax.swing.JComponent
import javax.swing.JPanel

class GutterMarksConfigurable : Configurable {
    private val showLocalMarks = JBCheckBox("Show local marks (a-z)")
    private val showAutomaticMarks = JBCheckBox("Show automatic and special marks")
    private val disabledMarks = JBTextField()
    private var panel: JPanel? = null

    override fun getDisplayName(): String = "IdeaVim Gutter Marks"

    override fun createComponent(): JComponent {
        disabledMarks.emptyText.text = "For example: .'\"[]<>^"

        panel = FormBuilder.createFormBuilder()
            .addComponent(showLocalMarks)
            .addComponent(showAutomaticMarks)
            .addLabeledComponent(JBLabel("Hide these marks:"), disabledMarks)
            .addComponent(JBLabel("Enter mark characters without separators. Global marks (A-Z) are never displayed."))
            .addComponentFillVertically(JPanel(), 0)
            .panel

        reset()
        return panel!!
    }

    override fun isModified(): Boolean {
        val state = settings().state
        return showLocalMarks.isSelected != state.showLocalMarks ||
            showAutomaticMarks.isSelected != state.showAutomaticMarks ||
            disabledMarks.text != state.disabledMarks
    }

    override fun apply() {
        val state = settings().state
        state.showLocalMarks = showLocalMarks.isSelected
        state.showAutomaticMarks = showAutomaticMarks.isSelected
        state.disabledMarks = disabledMarks.text
    }

    override fun reset() {
        val state = settings().state
        showLocalMarks.isSelected = state.showLocalMarks
        showAutomaticMarks.isSelected = state.showAutomaticMarks
        disabledMarks.text = state.disabledMarks
    }

    override fun disposeUIResources() {
        panel = null
    }

    private fun settings(): GutterMarksSettings =
        ApplicationManager.getApplication().getService(GutterMarksSettings::class.java)
}

package dev.abelenkikh.guttermarks

import com.intellij.openapi.components.PersistentStateComponent
import com.intellij.openapi.components.Service
import com.intellij.openapi.components.State
import com.intellij.openapi.components.Storage

@Service(Service.Level.APP)
@State(
    name = "IdeaVimGutterMarksSettings",
    storages = [Storage("ideavim-gutter-marks.xml")],
)
class GutterMarksSettings : PersistentStateComponent<GutterMarksSettings.State> {
    data class State(
        var showLocalMarks: Boolean = true,
        var showAutomaticMarks: Boolean = true,
        var disabledMarks: String = "",
    )

    private var state = State()

    override fun getState(): State = state

    override fun loadState(state: State) {
        this.state = state
    }

    fun isVisible(mark: Char): Boolean {
        if (mark in state.disabledMarks.toSet()) return false

        return when (mark) {
            in 'a'..'z' -> state.showLocalMarks
            in 'A'..'Z' -> false
            else -> state.showAutomaticMarks
        }
    }
}

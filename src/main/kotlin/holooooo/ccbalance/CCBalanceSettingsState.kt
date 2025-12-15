package holooooo.ccbalance

import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.components.PersistentStateComponent
import com.intellij.openapi.components.Service
import com.intellij.openapi.components.State
import com.intellij.openapi.components.Storage

/**
 * 持久化存储Cookie和设置
 */
@Service(Service.Level.APP)
@State(
    name = "CCBalanceSettings",
    storages = [Storage("CCBalanceSettings.xml")]
)
class CCBalanceSettingsState : PersistentStateComponent<CCBalanceSettingsState.State> {

    data class State(
        var cookie: String = "",
        var refreshIntervalSeconds: Int = 60
    )

    private var myState = State()

    override fun getState(): State = myState

    override fun loadState(state: State) {
        myState = state
    }

    var cookie: String
        get() = myState.cookie
        set(value) {
            myState.cookie = value
        }

    var refreshIntervalSeconds: Int
        get() = myState.refreshIntervalSeconds
        set(value) {
            myState.refreshIntervalSeconds = value
        }

    companion object {
        fun getInstance(): CCBalanceSettingsState {
            return ApplicationManager.getApplication().getService(CCBalanceSettingsState::class.java)
        }
    }
}

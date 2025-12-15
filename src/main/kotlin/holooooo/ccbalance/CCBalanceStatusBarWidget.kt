package holooooo.ccbalance

import com.intellij.ide.BrowserUtil
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.Messages
import com.intellij.openapi.ui.popup.JBPopupFactory
import com.intellij.openapi.ui.popup.PopupStep
import com.intellij.openapi.ui.popup.util.BaseListPopupStep
import com.intellij.openapi.wm.StatusBar
import com.intellij.openapi.wm.StatusBarWidget
import com.intellij.openapi.wm.StatusBarWidgetFactory
import com.intellij.util.Consumer
import java.awt.Component
import java.awt.event.MouseEvent
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit
import javax.swing.Icon

/**
 * 状态栏Widget工厂
 */
class CCBalanceStatusBarWidgetFactory : StatusBarWidgetFactory {

    companion object {
        const val WIDGET_ID = "CCBalanceStatusBarWidget"
    }

    override fun getId(): String = WIDGET_ID

    override fun getDisplayName(): String = "Claude Code Balance"

    override fun isAvailable(project: Project): Boolean = true

    override fun createWidget(project: Project): StatusBarWidget {
        return CCBalanceStatusBarWidget(project)
    }

    override fun disposeWidget(widget: StatusBarWidget) {
        (widget as? CCBalanceStatusBarWidget)?.dispose()
    }
}

/**
 * 状态栏Widget - 显示Claude Code余额
 */
class CCBalanceStatusBarWidget(private val project: Project) : StatusBarWidget, StatusBarWidget.TextPresentation {

    private var statusBar: StatusBar? = null
    private var displayText: String = "CC: 加载中..."
    private var tooltipText: String = "点击查看详情"
    private var lastBalanceData: BalanceData? = null
    private var lastError: String? = null

    private val scheduler: ScheduledExecutorService = Executors.newSingleThreadScheduledExecutor()
    private var scheduledTask: ScheduledFuture<*>? = null

    override fun ID(): String = CCBalanceStatusBarWidgetFactory.WIDGET_ID

    override fun getPresentation(): StatusBarWidget.WidgetPresentation = this

    override fun install(statusBar: StatusBar) {
        this.statusBar = statusBar
        startRefreshTask()
    }

    override fun dispose() {
        scheduledTask?.cancel(true)
        scheduler.shutdown()
    }

    override fun getText(): String = displayText

    override fun getAlignment(): Float = Component.CENTER_ALIGNMENT

    override fun getTooltipText(): String = tooltipText

    override fun getClickConsumer(): Consumer<MouseEvent>? = Consumer { event ->
        showPopupMenu(event)
    }

    private fun startRefreshTask() {
        val settings = CCBalanceSettingsState.getInstance()
        val intervalSeconds = settings.refreshIntervalSeconds.toLong()

        // 立即执行一次
        refreshBalance()

        // 定时刷新
        scheduledTask = scheduler.scheduleAtFixedRate(
            { refreshBalance() },
            intervalSeconds,
            intervalSeconds,
            TimeUnit.SECONDS
        )
    }

    private fun refreshBalance() {
        val apiService = BalanceApiService.getInstance()
        val result = apiService.fetchBalance()

        ApplicationManager.getApplication().invokeLater {
            result.fold(
                onSuccess = { response ->
                    lastBalanceData = response.data
                    lastError = null
                    updateDisplay(response.data)
                },
                onFailure = { error ->
                    lastError = error.message
                    lastBalanceData = null
                    displayText = "CC: ⚠️ 错误"
                    tooltipText = "获取余额失败: ${error.message}\n点击重试或配置Cookie"
                }
            )
            statusBar?.updateWidget(ID())
        }
    }

    private fun updateDisplay(data: BalanceData?) {
        if (data == null) {
            displayText = "CC: --"
            tooltipText = "无数据"
            return
        }

        // 显示今日剩余/总额
        displayText = String.format("CC: %.1f/%.0f", data.dailyRemaining, data.dailyTotal)

        // 详细tooltip
        tooltipText = buildString {
            appendLine("━━━ Claude Code 余额 ━━━")
            appendLine()
            appendLine("📅 今日")
            appendLine("  剩余: %.2f / %.0f".format(data.dailyRemaining, data.dailyTotal))
            appendLine("  已用: %.2f".format(data.todayCost))
            appendLine("  请求: ${data.todayRequests} 次")
            appendLine("  Token: ${formatNumber(data.todayTokens)}")
            appendLine()
            appendLine("📆 本月")
            appendLine("  剩余: %.2f / %.0f".format(data.monthRemaining, data.monthTotal))
            appendLine("  Token: ${formatNumber(data.monthTokens)}")
            appendLine()
            appendLine("🕐 更新: ${data.lastUpdated}")
            appendLine()
            append("点击查看更多选项")
        }
    }

    private fun formatNumber(num: Long): String {
        return when {
            num >= 1_000_000 -> String.format("%.1fM", num / 1_000_000.0)
            num >= 1_000 -> String.format("%.1fK", num / 1_000.0)
            else -> num.toString()
        }
    }

    private fun showPopupMenu(event: MouseEvent) {
        val menuItems = mutableListOf<PopupMenuItem>()

        // 如果有数据，显示详细信息
        lastBalanceData?.let { data ->
            menuItems.add(PopupMenuItem("📊 今日: %.2f / %.0f".format(data.dailyRemaining, data.dailyTotal), null))
            menuItems.add(PopupMenuItem("📈 本月: %.2f / %.0f".format(data.monthRemaining, data.monthTotal), null))
            menuItems.add(PopupMenuItem("─────────────", null))
        }

        // 如果有错误，显示错误信息
        lastError?.let {
            menuItems.add(PopupMenuItem("⚠️ 错误: $it", null))
            menuItems.add(PopupMenuItem("─────────────", null))
        }

        menuItems.add(PopupMenuItem("🔄 立即刷新", PopupAction.REFRESH))
        menuItems.add(PopupMenuItem("🔑 配置Cookie", PopupAction.CONFIGURE_COOKIE))
        menuItems.add(PopupMenuItem("🌐 打开登录页面", PopupAction.OPEN_LOGIN))
        menuItems.add(PopupMenuItem("⚙️ 设置刷新间隔", PopupAction.SET_INTERVAL))

        val step = object : BaseListPopupStep<PopupMenuItem>("Claude Code Balance", menuItems) {
            override fun getTextFor(value: PopupMenuItem): String = value.text

            override fun onChosen(selectedValue: PopupMenuItem, finalChoice: Boolean): PopupStep<*>? {
                when (selectedValue.action) {
                    PopupAction.REFRESH -> {
                        ApplicationManager.getApplication().executeOnPooledThread {
                            refreshBalance()
                        }
                    }
                    PopupAction.CONFIGURE_COOKIE -> showCookieDialog()
                    PopupAction.OPEN_LOGIN -> {
                        BrowserUtil.browse(BalanceApiService.getInstance().getLoginUrl())
                    }
                    PopupAction.SET_INTERVAL -> showIntervalDialog()
                    null -> {} // 信息项，不做任何操作
                }
                return FINAL_CHOICE
            }

            override fun isSelectable(value: PopupMenuItem): Boolean {
                return value.action != null
            }
        }

        JBPopupFactory.getInstance()
            .createListPopup(step)
            .showUnderneathOf(event.component)
    }

    private fun showCookieDialog() {
        val settings = CCBalanceSettingsState.getInstance()
        val currentCookie = settings.cookie

        val newCookie = Messages.showMultilineInputDialog(
            project,
            "请输入Cookie（从浏览器开发者工具中获取）：\n\n提示：登录后从请求头中复制完整的Cookie值",
            "配置Cookie",
            currentCookie,
            null,
            null
        )

        if (newCookie != null && newCookie != currentCookie) {
            settings.cookie = newCookie.trim()
            ApplicationManager.getApplication().executeOnPooledThread {
                refreshBalance()
            }
        }
    }

    private fun showIntervalDialog() {
        val settings = CCBalanceSettingsState.getInstance()
        val currentInterval = settings.refreshIntervalSeconds

        val input = Messages.showInputDialog(
            project,
            "请输入刷新间隔（秒）：",
            "设置刷新间隔",
            null,
            currentInterval.toString(),
            null
        )

        input?.toIntOrNull()?.let { newInterval ->
            if (newInterval >= 10) {  // 最小10秒
                settings.refreshIntervalSeconds = newInterval
                // 重启定时任务
                scheduledTask?.cancel(false)
                scheduledTask = scheduler.scheduleAtFixedRate(
                    { refreshBalance() },
                    newInterval.toLong(),
                    newInterval.toLong(),
                    TimeUnit.SECONDS
                )
                Messages.showInfoMessage(project, "刷新间隔已设置为 $newInterval 秒", "设置成功")
            } else {
                Messages.showWarningDialog(project, "刷新间隔不能小于10秒", "设置失败")
            }
        }
    }

    private data class PopupMenuItem(val text: String, val action: PopupAction?)

    private enum class PopupAction {
        REFRESH,
        CONFIGURE_COOKIE,
        OPEN_LOGIN,
        SET_INTERVAL
    }
}

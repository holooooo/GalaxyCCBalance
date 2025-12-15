package holooooo.ccbalance

import com.google.gson.Gson
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.components.Service
import com.intellij.openapi.diagnostic.Logger
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration

/**
 * 余额API服务
 */
@Service(Service.Level.APP)
class BalanceApiService {

    private val logger = Logger.getInstance(BalanceApiService::class.java)
    private val gson = Gson()
    private val httpClient = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(10))
        .build()

    companion object {
        private const val API_URL = "https://cc.yhlxj.com/8081/api/applet/claude/code/get/dashboard"
        private const val LOGIN_URL = "https://cc.yhlxj.com/claude/web/"

        fun getInstance(): BalanceApiService {
            return ApplicationManager.getApplication().getService(BalanceApiService::class.java)
        }
    }

    /**
     * 获取余额数据
     * @return BalanceResponse 或 null（如果请求失败）
     */
    fun fetchBalance(): Result<BalanceResponse> {
        val settings = CCBalanceSettingsState.getInstance()
        val cookie = settings.cookie

        if (cookie.isBlank()) {
            return Result.failure(Exception("Cookie未配置，请先登录"))
        }

        return try {
            val request = HttpRequest.newBuilder()
                .uri(URI.create(API_URL))
                .timeout(Duration.ofSeconds(30))
                .header("accept", "application/json, text/plain, */*")
                .header("accept-language", "zh-CN,zh;q=0.9")
                .header("cache-control", "no-cache")
                .header("Cookie", cookie)
                .header("pragma", "no-cache")
                .header("referer", "https://cc.yhlxj.com/claude/web/")
                .header("sys_type", "shop")
                .header(
                    "user-agent",
                    "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/142.0.0.0 Safari/537.36"
                )
                .GET()
                .build()

            val response = httpClient.send(request, HttpResponse.BodyHandlers.ofString())

            if (response.statusCode() == 200) {
                val balanceResponse = gson.fromJson(response.body(), BalanceResponse::class.java)
                if (balanceResponse.success && balanceResponse.data != null) {
                    Result.success(balanceResponse)
                } else {
                    Result.failure(Exception("API返回失败: ${balanceResponse.message}"))
                }
            } else {
                Result.failure(Exception("HTTP错误: ${response.statusCode()}"))
            }
        } catch (e: Exception) {
            logger.warn("获取余额失败", e)
            Result.failure(e)
        }
    }

    /**
     * 获取登录URL
     */
    fun getLoginUrl(): String = LOGIN_URL
}

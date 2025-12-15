package holooooo.ccbalance

import com.google.gson.annotations.SerializedName

/**
 * API响应数据模型
 */
data class BalanceResponse(
    val code: Int,
    val message: String,
    val success: Boolean,
    val data: BalanceData?
)

data class BalanceData(
    @SerializedName("daily_remaining")
    val dailyRemaining: Double,
    @SerializedName("daily_total")
    val dailyTotal: Double,
    @SerializedName("last_updated")
    val lastUpdated: String,
    @SerializedName("month_remaining")
    val monthRemaining: Double,
    @SerializedName("month_tokens")
    val monthTokens: Long,
    @SerializedName("month_total")
    val monthTotal: Double,
    @SerializedName("today_cost")
    val todayCost: Double,
    @SerializedName("today_requests")
    val todayRequests: Int,
    @SerializedName("today_tokens")
    val todayTokens: Long,
    @SerializedName("user_id")
    val userId: Long
)

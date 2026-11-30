package ntu.ntth.grandsoniq.core.common

/**
 * Trạng thái dữ liệu dùng chung cho tầng Repository / ViewModel theo chuẩn UDF.
 */
sealed interface UiState<out T> {
    data object Idle : UiState<Nothing>
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(
        val message: String,
        val throwable: Throwable? = null
    ) : UiState<Nothing>
}

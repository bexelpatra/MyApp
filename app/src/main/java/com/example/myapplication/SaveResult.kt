package com.example.myapplication

/**
 * Sealed class representing the result of a location save operation.
 */
sealed class SaveResult {
    data class Success(val data: String) : SaveResult()

    sealed class Error : SaveResult() {
        object LocationTimeout : Error()
        object LocationUnavailable : Error()
        object StorageError : Error()
        object PermissionDenied : Error()
        data class Unknown(val message: String?) : Error()

        fun getLocalizedMessage(): String {
            return when (this) {
                is LocationTimeout -> "위치 확인 시간 초과"
                is LocationUnavailable -> "위치를 확인할 수 없습니다"
                is StorageError -> "저장 공간 오류"
                is PermissionDenied -> "권한이 필요합니다"
                is Unknown -> "저장 실패: ${message ?: "알 수 없는 오류"}"
            }
        }
    }
}

/**
 * Sealed class representing the current state of the widget.
 */
sealed class WidgetState {
    object Idle : WidgetState()
    object Loading : WidgetState()
    data class Success(val message: String) : WidgetState()
    data class Error(val error: SaveResult.Error) : WidgetState()
}

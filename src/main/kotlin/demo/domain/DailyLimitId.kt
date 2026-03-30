package demo.domain

import java.io.Serializable
import java.time.LocalDate

/**
 * Вспомогательный класс для составного первичного ключа DailyLimit.
 *
 * @property limitDate Бизнес-дата
 * @property flowType Тип потока обработки
 */
open class DailyLimitId : Serializable {
    open var limitDate: LocalDate = LocalDate.now()
    open var flowType: String = ""

    companion object {
        private const val serialVersionUID = 1L
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is DailyLimitId) return false
        return limitDate == other.limitDate && flowType == other.flowType
    }

    override fun hashCode(): Int {
        var result = limitDate.hashCode()
        result = 31 * result + flowType.hashCode()
        return result
    }
}

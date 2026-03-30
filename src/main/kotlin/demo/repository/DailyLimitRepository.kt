package demo.repository

import demo.domain.DailyLimit
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import org.springframework.stereotype.Repository
import java.time.LocalDate

/**
 * Репозиторий для работы с дневными лимитами.
 *
 * Предоставляет методы для управления лимитами с поддержкой
 * пессимистичной блокировки для корректной работы в multi-instance окружении.
 */
@Repository
interface DailyLimitRepository : JpaRepository<DailyLimit, DailyLimitId> {

    /**
     * Находит лимит без блокировки (для чтения).
     *
     * @param limitDate Дата лимита
     * @param flowType Тип потока
     * @return Лимит или null
     */
    fun findByLimitDateAndFlowType(
        limitDate: LocalDate,
        flowType: String,
    ): DailyLimit?

    /**
     * Находит все лимиты на указанную дату.
     *
     * @param limitDate Дата лимита
     * @return Список лимитов
     */
    fun findByLimitDate(limitDate: LocalDate): List<DailyLimit>

    /**
     * Пытается получить слот в лимите (атомарная операция).
     * Увеличивает счётчик только если есть доступные слоты.
     *
     * @param limitDate Дата лимита
     * @param flowType Тип потока
     * @return Количество обновлённых строк (1 если успех, 0 если лимит исчерпан)
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(
        """
        UPDATE DailyLimit dl 
        SET dl.successCount = dl.successCount + 1,
            dl.updatedAt = CURRENT_TIMESTAMP 
        WHERE dl.limitDate = :limitDate 
          AND dl.flowType = :flowType 
          AND dl.successCount < dl.maxCount
    """,
    )
    fun acquireSlot(
        @Param("limitDate") limitDate: LocalDate,
        @Param("flowType") flowType: String,
    ): Int

    /**
     * Освобождает слот в лимите (при ошибке).
     * Уменьшает счётчик только если он больше 0.
     *
     * @param limitDate Дата лимита
     * @param flowType Тип потока
     * @return Количество обновлённых строк
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(
        """
        UPDATE DailyLimit dl 
        SET dl.successCount = dl.successCount - 1,
            dl.updatedAt = CURRENT_TIMESTAMP 
        WHERE dl.limitDate = :limitDate 
          AND dl.flowType = :flowType 
          AND dl.successCount > 0
    """,
    )
    fun releaseSlot(
        @Param("limitDate") limitDate: LocalDate,
        @Param("flowType") flowType: String,
    ): Int
}

/**
 * Идентификатор для составного первичного ключа DailyLimit.
 */
data class DailyLimitId(
    val limitDate: LocalDate,
    val flowType: String,
)

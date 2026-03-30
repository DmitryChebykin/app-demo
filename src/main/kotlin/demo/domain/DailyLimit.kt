package demo.domain

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.IdClass
import jakarta.persistence.Table
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * Сущность суточного лимита на передачу досье в госорганы.
 *
 * **Бизнес-контекст:**
 * Государственные системы (Росреестр) устанавливают суточные лимиты на количество
 * принимаемых документов от банков. Например, не более 300 ипотечных досье в день.
 * Это сущность гарантирует соблюдение таких регуляторных требований.
 *
 * **Ключевые особенности:**
 * - Использует бизнес-даты, а не системное время (важно для тестирования)
 * - Pre-increment паттерн: счётчик увеличивается ДО получения слота
 * - Pessimistic locking для безопасной работы в кластере (несколько Kubernetes pods)
 *
 * **Семантика счётчика successCount:**
 * - Увеличивается ПЕРЕД отправкой (pre-increment) - атомарная операция получения слота
 * - Уменьшается при ошибке отправки (releaseSlot)
 * - Не изменяется при успешной отправке (слот "потреблен")
 *
 * **Пример:** Если лимит = 300 и successCount = 298, то доступны еще 2 слота.
 * При успешном получении слота successCount становится 299.
 *
 * @property limitDate Бизнес-дата (первичный ключ)
 * @property flowType Тип потока обработки: `MORTGAGE_REGISTRATION` (первичный ключ)
 * @property maxCount Максимальное количество досье в день (регуляторный лимит)
 * @property successCount Текущее количество занятых слотов (не успешных отправок!)
 * @property createdAt Дата и время создания записи
 * @property updatedAt Дата и время последнего обновления
 */
@Entity
@Table(name = "daily_limit")
@IdClass(DailyLimitId::class)
open class DailyLimit(
    @Id
    @Column(name = "limit_date", nullable = false)
    open var limitDate: LocalDate,
    @Id
    @Column(name = "flow_type", nullable = false)
    open var flowType: String,
    /** Максимально допустимое количество заявок */
    @Column(name = "max_count", nullable = false)
    open var maxCount: Int,
    /** Текущее количество успешно обработанных заявок */
    @Column(name = "success_count", nullable = false)
    open var successCount: Int = 0,
    /** Временная метка создания */
    @Column(name = "created_at", nullable = false, updatable = false)
    open var createdAt: LocalDateTime = LocalDateTime.now(),
    /** Временная метка последнего обновления */
    @Column(name = "updated_at", nullable = false)
    open var updatedAt: LocalDateTime = LocalDateTime.now(),
) {
    protected constructor() : this(
        limitDate = LocalDate.MIN,
        flowType = "",
        maxCount = 0,
        successCount = 0,
        createdAt = LocalDateTime.MIN,
        updatedAt = LocalDateTime.MIN,
    )

    /**
     * Проверяет, доступен ли ещё слот для обработки.
     * @return true если слот доступен, false если лимит исчерпан
     */
    fun hasAvailableSlot(): Boolean = successCount < maxCount
}

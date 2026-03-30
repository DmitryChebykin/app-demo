package demo.domain

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * Сущность бизнес-часов для управления бизнес-датой системы.
 *
 * **Бизнес-контекст:**
 * В банковских системах часто используется понятие "операционного дня", который может
 * отличаться от календарного. Например, операционный день заканчивается в 20:00,
 * а после этого времени все операции относятся к следующему бизнес-дню.
 *
 * Для этой демонстрации бизнес-часы позволяют:
 * - Симулировать переход на следующий день без ожидания реального времени
 * - Тестировать логику суточных лимитов (например, обрабатывать заявки "завтра")
 * - Демонстрировать работу планировщика на границе дней
 *
 * **Ключевые особенности:**
 * - Singleton паттерн (всегда одна запись с id = 1)
 * - Используется вместо системного времени при проверке суточных лимитов
 * - Поддерживает сдвиг вперед/назад и сброс к текущей дате
 *
 * **Пример использования:**
 * ```
 * POST /api/v1/demo/clock/shift-forward?days=1
 * // Все NEW заявки с businessDate = "завтра" станут доступны для обработки
 * ```
 *
 * @property id Идентификатор записи (всегда 1, singleton)
 * @property flowDate Текущая бизнес-дата (используется для суточных лимитов)
 * @property updatedAt Дата и время последнего изменения
 */
@Entity
@Table(name = "business_clock")
open class BusinessClock(
    @Id
    @Column(name = "id", nullable = false)
    open var id: Long = 1,
    /** Текущая бизнес-дата */
    @Column(name = "flow_date", nullable = false, columnDefinition = "DATE")
    open var flowDate: LocalDate = LocalDate.now(),
    /** Временная метка последнего обновления */
    @Column(name = "updated_at", nullable = false)
    open var updatedAt: LocalDateTime = LocalDateTime.now(),
)

@file:Suppress("ktlint:standard:no-wildcard-imports")

package demo.repository

import demo.domain.RequestStatus
import demo.domain.ServiceRequest
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import org.springframework.stereotype.Repository
import java.time.LocalDate
import java.util.*

/**
 * Репозиторий для работы с заявками на обслуживание.
 *
 * Предоставляет методы для поиска, создания и обновления заявок,
 * а также специализированные запросы для обработки batch-запросов.
 */
@Repository
interface ServiceRequestRepository : JpaRepository<ServiceRequest, UUID> {
    /**
     * Находит заявки по статусу для обработки.
     * Выбирает заявки, готовые к отправке, с лимитом для предотвращения
     * обработки слишком большого количества за один раз.
     *
     * @param status Статус для поиска
     * @param limit Максимальное количество заявок
     * @return Список заявок
     */
    fun findByStatus(
        status: RequestStatus,
        limit: org.springframework.data.domain.Pageable,
    ): List<ServiceRequest>

    /**
     * Находит заявки по типу потока и бизнес-дате.
     *
     * @param flowType Тип потока
     * @param businessDate Бизнес-дата
     * @return Список заявок
     */
    fun findByFlowTypeAndBusinessDate(
        flowType: String,
        businessDate: LocalDate,
    ): List<ServiceRequest>

    /**
     * Проверяет существование заявки по внешнему идентификатору.
     *
     * @param externalId Внешний идентификатор
     * @return true если заявка существует
     */
    fun existsByExternalId(externalId: String): Boolean

    /**
     * Подсчитывает количество заявок по статусу.
     *
     * @param status Статус для подсчёта
     * @return Количество заявок
     */
    fun countByStatus(status: RequestStatus): Long

    /**
     * Обновляет статус заявки.
     *
     * @param id Идентификатор заявки
     * @param newStatus Новый статус
     * @param lastError Сообщение об ошибке (nullable)
     * @return Количество обновлённых записей
     */
    @Modifying
    @Query(
        """
        UPDATE ServiceRequest sr 
        SET sr.status = :newStatus, 
            sr.updatedAt = CURRENT_TIMESTAMP,
            sr.lastError = :lastError 
        WHERE sr.id = :id
    """,
    )
    fun updateStatus(
        @Param("id") id: UUID,
        @Param("newStatus") newStatus: RequestStatus,
        @Param("lastError") lastError: String?,
    ): Int

    /**
     * Увеличивает счётчик попыток отправки.
     *
     * @param id Идентификатор заявки
     * @return Количество обновлённых записей
     */
    @Modifying
    @Query(
        """
        UPDATE ServiceRequest sr
        SET sr.sendAttempts = sr.sendAttempts + 1,
            sr.updatedAt = CURRENT_TIMESTAMP
        WHERE sr.id = :id
    """,
    )
    fun incrementSendAttempts(
        @Param("id") id: UUID,
    ): Int

    /**
     * Массово обновляет статус заявок с NEW на READY_TO_SEND.
     *
     * Имитирует завершение процесса валидации и обогащения данных.
     * Все заявки со статусом NEW переводятся в READY_TO_SEND.
     *
     * @return Количество обновлённых записей
     */
    @Modifying
    @Query(
        """
        UPDATE ServiceRequest sr
        SET sr.status = 'READY_TO_SEND',
            sr.updatedAt = CURRENT_TIMESTAMP
        WHERE sr.status = 'NEW'
    """,
    )
    fun markNewRequestsAsReady(): Int
}

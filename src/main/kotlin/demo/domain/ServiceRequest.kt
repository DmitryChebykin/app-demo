package demo.domain

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.*

/**
 * Сущность заявки на передачу ипотечного досье в госорганы (Росреестр).
 *
 * **Бизнес-контекст:**
 * Банковская система формирует ZIP-архивы с ипотечными досье и передает их
 * в государственную систему (например, Росреестр) для регистрации прав собственности.
 * Each dossier represents a mortgage application that needs to be officially registered.
 *
 * **Ключевые особенности:**
 * - Поддержка суточных лимитов на количество передаваемых досье (регуляторные требования)
 * - Распределенная обработка между несколькими инстансами (Kubernetes pods)
 * - Использование бизнес-часов вместо системного времени
 * - Атомарное получение слота в лимите перед отправкой (pre-increment pattern)
 *
 * **Пример реального кейса:** Банк имеет лимит 300 передаваемых досье в день
 * для типа потока `MORTGAGE_REGISTRATION`. При достижении лимита заявки переходят
 * в статус `WAITING_DAILY_LIMIT` и обрабатываются на следующий бизнес-день.
 *
 * @property id Уникальный идентификатор (UUID)
 * @property externalId Внешний идентификатор досье (ID заявки в банковской системе)
 * @property flowType Тип потока обработки: `MORTGAGE_REGISTRATION` (ипотечное досье в Росреестр)
 * @property status Текущий статус заявки (см. [RequestStatus])
 * @property payload JSON-данные досье (метаданные, информация о заемщике и объекте недвижимости)
 * @property sendAttempts Счётчик попыток отправки
 * @property lastError Последняя ошибка при отправке
 * @property createdAt Дата и время создания заявки
 * @property updatedAt Дата и время последнего обновления
 * @property businessDate Бизнес-дата привязки (используется для суточных лимитов)
 */
@Entity
@Table(name = "service_request")
data class ServiceRequest(
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    var id: UUID? = null,
    /** Внешний идентификатор для интеграций */
    @Column(name = "external_id", nullable = false, unique = true)
    var externalId: String = "",
    /** Тип потока обработки */
    @Column(name = "flow_type", nullable = false)
    var flowType: String = "",
    /** Текущий статус заявки */
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    var status: RequestStatus = RequestStatus.NEW,
    /** JSON-полезная нагрузка */
    @Column(name = "payload", columnDefinition = "TEXT")
    var payload: String? = null,
    /** Счётчик попыток отправки */
    @Column(name = "send_attempts", nullable = false)
    var sendAttempts: Int = 0,
    /** Сообщение последней ошибки */
    @Column(name = "last_error", columnDefinition = "TEXT")
    var lastError: String? = null,
    /** Временная метка создания */
    @Column(name = "created_at", nullable = false, updatable = false)
    var createdAt: LocalDateTime = LocalDateTime.now(),
    /** Временная метка последнего обновления */
    @Column(name = "updated_at", nullable = false)
    var updatedAt: LocalDateTime = LocalDateTime.now(),
    /** Идентификатор бизнес-даты для отслеживания */
    @Column(name = "business_date", nullable = false)
    var businessDate: LocalDate = LocalDate.now(),
)

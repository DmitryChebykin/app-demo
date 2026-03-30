package demo.domain

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.LocalDateTime

/**
 * Сущность настройки приложения (toggle).
 *
 * Хранит конфигурационные параметры системы в виде ключ-значение.
 * Позволяет динамически изменять настройки без перезагрузки приложения.
 *
 * Пример использования:
 * - daily.limit.default.ZIP_UPLOAD = 300
 * - demo.transfer.success-probability = 0.8
 *
 * @property toggleKey Уникальный ключ настройки
 * @property toggleValue Значение настройки
 * @property updatedAt Дата и время последнего обновления
 */
@Entity
@Table(name = "app_toggle")
data class AppToggle(
    @Id
    @Column(name = "toggle_key", nullable = false, unique = true)
    val toggleKey: String = "",
    /** Значение параметра (может быть числом, строкой и т.д.) */
    @Column(name = "toggle_value", nullable = false)
    var toggleValue: String = "",
    /** Временная метка последнего изменения */
    @Column(name = "updated_at", nullable = false)
    var updatedAt: LocalDateTime = LocalDateTime.now(),
) {
    // No-args constructor required by JPA
    constructor() : this("", "", LocalDateTime.now())
}

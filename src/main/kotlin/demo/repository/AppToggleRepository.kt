package demo.repository

import demo.domain.AppToggle
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository

/**
 * Репозиторий для работы с настройками приложения (toggles).
 *
 * Позволяет динамически получать и изменять конфигурационные параметры
 * без перезагрузки приложения.
 */
@Repository
interface AppToggleRepository : JpaRepository<AppToggle, String> {
    /**
     * Находит значение toggle по ключу.
     *
     * @param toggleKey Ключ настройки
     * @return Значение или null
     */
    fun findByToggleKey(toggleKey: String): AppToggle?

}
